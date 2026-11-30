/**
 * Aggregation (twice a day) into `benchmark_v1.json` (format in docs/BENCHMARK.md).
 *
 * The heavy lifting is done in SQL (COUNT DISTINCT / SUM / SUM of squares per cell)
 * so the Worker never loads raw rows into memory. Cells and hourly slots with fewer
 * than [MIN_PARTICIPANTS] distinct participant IDs are dropped twice: in SQL
 * (HAVING) and again in [buildCell].
 */

import { dayString } from "./validate";

export const MODEL_VERSION = 6;
export const MIN_PARTICIPANTS = 5;
export const WINDOW_DAYS = 28;
export const MIN_COVERAGE_PCT = 80;
export const MAX_TABLE_BYTES = 256 * 1024;
export const TABLE_NAME = "benchmark_v1.json";

/** Stat name in the JSON → column, decimals of the published mean/sd. */
const METRICS = [
  { key: "final", column: "final", decimals: 1 },
  { key: "avg", column: "avg", decimals: 1 },
  { key: "managedMin", column: "managed_min", decimals: 0 },
  { key: "screenMin", column: "screen_min", decimals: 0 },
  { key: "unlocks", column: "unlocks", decimals: 0 },
  { key: "longestRestMin", column: "longest_rest_min", decimals: 0 },
] as const;

const HOURS = Array.from({ length: 24 }, (_, h) => h);

/** Optional breakdowns. Only one at a time, never crossed, to keep cells large. */
const DIMENSIONS = [
  { key: null, column: null },
  { key: "lifestyle", column: "lifestyle" },
  { key: "ageBand", column: "age_band" },
  { key: "gender", column: "gender" },
] as const;

type DimensionKey = "lifestyle" | "ageBand" | "gender";
const DIMENSION_ORDER: (DimensionKey | null)[] = [null, "lifestyle", "ageBand", "gender"];
const DAY_TYPE_ORDER = ["all", "weekday", "weekend"];

export interface Stat {
  mean: number;
  sd: number;
}

export interface Cell {
  dayType: "all" | "weekday" | "weekend";
  lifestyle?: string;
  ageBand?: string;
  gender?: string;
  participants: number;
  final: Stat | null;
  avg: Stat | null;
  managedMin: Stat | null;
  screenMin: Stat | null;
  unlocks: Stat | null;
  longestRestMin: Stat | null;
  hourly: (Stat | null)[];
}

export interface BenchmarkTable {
  schema: 1;
  generatedAt: string;
  windowDays: number;
  modelVersion: number;
  minParticipants: number;
  cells: Cell[];
}

/** One row of the aggregate SQL: sums per metric and per hour. */
export type AggregateRow = Record<string, number | string | null>;

function round(v: number, decimals: number): number {
  const f = 10 ** decimals;
  return Math.round(v * f) / f;
}

/** Mean and sample standard deviation from n, Σx and Σx². Null when n = 0. */
export function statFromSums(n: number, sum: number, sumSq: number, decimals = 1): Stat | null {
  if (!(n > 0)) return null;
  const mean = sum / n;
  const variance = n > 1 ? Math.max(0, (sumSq - (sum * sum) / n) / (n - 1)) : 0;
  return { mean: round(mean, decimals), sd: round(Math.sqrt(variance), decimals) };
}

function n(row: AggregateRow, key: string): number {
  const v = row[key];
  return typeof v === "number" ? v : Number(v ?? 0);
}

/** Builds one cell from an aggregate row, or null when it has fewer than 5 participants. */
export function buildCell(row: AggregateRow, minParticipants = MIN_PARTICIPANTS): Cell | null {
  const participants = n(row, "participants");
  if (participants < minParticipants) return null;
  const dayType = row.day_type as Cell["dayType"];
  const cell: Cell = {
    dayType,
    participants,
    final: null, avg: null, managedMin: null, screenMin: null, unlocks: null, longestRestMin: null,
    hourly: [],
  };
  const dimKey = row.dim_key as DimensionKey | null;
  if (dimKey) cell[dimKey] = String(row.dim_value);
  const rows = n(row, "rows");
  for (const m of METRICS) {
    cell[m.key] = statFromSums(rows, n(row, `${m.column}_s`), n(row, `${m.column}_q`), m.decimals);
  }
  cell.hourly = HOURS.map((h) =>
    n(row, `h${h}_p`) >= minParticipants
      ? statFromSums(n(row, `h${h}_n`), n(row, `h${h}_s`), n(row, `h${h}_q`), 1)
      : null,
  );
  return cell;
}

/** Inclusive date window: the 28 local dates before the run's UTC date. */
export function windowFor(todayEpochDay: number): { from: string; to: string } {
  return { from: dayString(todayEpochDay - WINDOW_DAYS), to: dayString(todayEpochDay - 1) };
}

const FILTERS = [
  "date >= ?1",
  "date <= ?2",
  "coverage_pct >= ?3",
  "imported = 0",
  "usage_period <> '<7'",
  "model_version = ?4",
];

function groupParts(byDayType: boolean, dim: (typeof DIMENSIONS)[number]) {
  return {
    select: [
      byDayType ? "day_type AS day_type" : "'all' AS day_type",
      dim.key ? `'${dim.key}' AS dim_key` : "NULL AS dim_key",
      dim.column ? `${dim.column} AS dim_value` : "NULL AS dim_value",
    ],
    where: dim.column ? [...FILTERS, `${dim.column} <> 'none'`] : FILTERS,
    group: [byDayType ? "day_type" : null, dim.column].filter((g): g is string => g !== null),
  };
}

/** One row per cell: participants and Σx, Σx² per metric. */
function metricsSql(byDayType: boolean, dim: (typeof DIMENSIONS)[number]): string {
  const g = groupParts(byDayType, dim);
  const cols = [
    ...g.select,
    "COUNT(DISTINCT pid) AS participants",
    "COUNT(*) AS rows",
    ...METRICS.flatMap((m) => [`SUM(${m.column}) AS ${m.column}_s`, `SUM(CAST(${m.column} AS REAL) * ${m.column}) AS ${m.column}_q`]),
  ];
  return [
    `SELECT ${cols.join(", ")} FROM daily WHERE ${g.where.join(" AND ")}`,
    g.group.length ? `GROUP BY ${g.group.join(", ")}` : "",
    "HAVING COUNT(DISTINCT pid) >= ?5",
  ].join(" ");
}

/**
 * One row per cell and hour (long format; D1 allows at most 100 result columns).
 * Hours reported by fewer than five participants are dropped here.
 */
function hourlySql(byDayType: boolean, dim: (typeof DIMENSIONS)[number]): string {
  const g = groupParts(byDayType, dim);
  const hours = HOURS.map((h) => `(${h})`).join(", ");
  const pick = `CASE hours.h ${HOURS.map((h) => `WHEN ${h} THEN h${h}`).join(" ")} END`;
  return [
    `WITH hours(h) AS (VALUES ${hours}),`,
    `slots AS (SELECT daily.*, hours.h AS hour, ${pick} AS v FROM daily CROSS JOIN hours WHERE ${g.where.join(" AND ")})`,
    `SELECT ${g.select.join(", ")}, hour, COUNT(DISTINCT pid) AS p, COUNT(*) AS n, SUM(v) AS s, SUM(CAST(v AS REAL) * v) AS q`,
    "FROM slots WHERE v IS NOT NULL",
    `GROUP BY ${[...g.group, "hour"].join(", ")}`,
    "HAVING COUNT(DISTINCT pid) >= ?5",
  ].join(" ");
}

const cellKey = (r: AggregateRow) => `${r.day_type}|${r.dim_key ?? ""}|${r.dim_value ?? ""}`;

function cellOrder(c: Cell): [number, number, string] {
  const dim = DIMENSION_ORDER.findIndex((d) => (d ? c[d] !== undefined : !c.lifestyle && !c.ageBand && !c.gender));
  const value = (c.lifestyle ?? c.ageBand ?? c.gender ?? "") as string;
  return [DAY_TYPE_ORDER.indexOf(c.dayType), dim, value];
}

export function sortCells(cells: Cell[]): Cell[] {
  return [...cells].sort((a, b) => {
    const x = cellOrder(a), y = cellOrder(b);
    return x[0] - y[0] || x[1] - y[1] || x[2].localeCompare(y[2]);
  });
}

/** Serializes the table; drops breakdown cells if it would exceed 256 KB. */
export function serializeTable(table: BenchmarkTable): string {
  let body = JSON.stringify(table);
  if (body.length > MAX_TABLE_BYTES) {
    body = JSON.stringify({ ...table, cells: table.cells.filter((c) => !c.lifestyle && !c.ageBand && !c.gender) });
  }
  return body;
}

export async function aggregate(db: D1Database, todayEpochDay: number): Promise<BenchmarkTable> {
  const { from, to } = windowFor(todayEpochDay);
  const groupings = [false, true].flatMap((byDayType) => DIMENSIONS.map((dim) => ({ byDayType, dim })));
  const bind = (sql: string) => db.prepare(sql).bind(from, to, MIN_COVERAGE_PCT, MODEL_VERSION, MIN_PARTICIPANTS);
  const results = await db.batch<AggregateRow>([
    ...groupings.map((g) => bind(metricsSql(g.byDayType, g.dim))),
    ...groupings.map((g) => bind(hourlySql(g.byDayType, g.dim))),
  ]);
  const metricRows = results.slice(0, groupings.length).flatMap((r) => r.results ?? []);
  const hourRows = results.slice(groupings.length).flatMap((r) => r.results ?? []);
  const byKey = new Map(metricRows.map((r) => [cellKey(r), { ...r }]));
  for (const h of hourRows) {
    const target = byKey.get(cellKey(h));
    if (!target) continue;
    const hour = n(h, "hour");
    target[`h${hour}_p`] = h.p ?? 0;
    target[`h${hour}_n`] = h.n ?? 0;
    target[`h${hour}_s`] = h.s ?? 0;
    target[`h${hour}_q`] = h.q ?? 0;
  }
  const cells = [...byKey.values()].map((row) => buildCell(row)).filter((c): c is Cell => c !== null);
  return {
    schema: 1,
    generatedAt: dayString(todayEpochDay),
    windowDays: WINDOW_DAYS,
    modelVersion: MODEL_VERSION,
    minParticipants: MIN_PARTICIPANTS,
    cells: sortCells(cells),
  };
}

export async function etagFor(body: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(body));
  const hex = [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
  return `"${hex.slice(0, 32)}"`;
}

/** Runs the aggregation and stores the result as the published snapshot. */
export async function publishBenchmark(db: D1Database, todayEpochDay: number): Promise<BenchmarkTable> {
  const table = await aggregate(db, todayEpochDay);
  const body = serializeTable(table);
  const etag = await etagFor(body);
  await db
    .prepare(
      "INSERT INTO snapshot (name, body, etag, generated_at) VALUES (?1, ?2, ?3, ?4) " +
        "ON CONFLICT(name) DO UPDATE SET body = excluded.body, etag = excluded.etag, generated_at = excluded.generated_at",
    )
    .bind(TABLE_NAME, body, etag, table.generatedAt)
    .run();
  return table;
}

export const RETENTION_DAYS = 365;

/** Deletes raw daily rows whose local date is older than 365 days. */
export async function pruneOldRows(db: D1Database, todayEpochDay: number): Promise<number> {
  const cutoff = dayString(todayEpochDay - RETENTION_DAYS);
  const r = await db.prepare("DELETE FROM daily WHERE date < ?1").bind(cutoff).run();
  return r.meta.changes ?? 0;
}
