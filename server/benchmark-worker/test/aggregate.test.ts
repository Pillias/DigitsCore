import { env } from "cloudflare:test";
import { beforeEach, describe, expect, it } from "vitest";
import { buildCell, MAX_TABLE_BYTES, publishBenchmark, pruneOldRows, statFromSums, windowFor, type AggregateRow } from "../src/aggregate";
import { upsertDaily } from "../src/index";
import { todayEpochDay, type DailyRow } from "../src/validate";
import { NOW, pid, row } from "./fixtures";

const TODAY = todayEpochDay(NOW);

async function insert(rows: DailyRow[]) {
  for (const r of rows) await upsertDaily(env.DB, r);
}

function finalScores(values: number[], base: Record<string, unknown> = {}, firstPid = 1): DailyRow[] {
  return values.map((v, i) =>
    row({ pid: pid(firstPid + i), ...base, score: { final: v, avg: v, min: 1, max: 99, hourly: new Array(24).fill(v) } }),
  );
}

beforeEach(async () => {
  await env.DB.batch([env.DB.prepare("DELETE FROM daily"), env.DB.prepare("DELETE FROM snapshot")]);
});

describe("statFromSums", () => {
  it("computes mean and sample standard deviation", () => {
    // 2, 4, 4, 4, 5, 5, 7, 9 → mean 5, sample sd √(32/7)
    const xs = [2, 4, 4, 4, 5, 5, 7, 9];
    const s = statFromSums(xs.length, xs.reduce((a, b) => a + b, 0), xs.reduce((a, b) => a + b * b, 0), 3);
    expect(s).toEqual({ mean: 5, sd: Math.round(Math.sqrt(32 / 7) * 1000) / 1000 });
  });

  it("returns null without data and sd 0 for one value", () => {
    expect(statFromSums(0, 0, 0)).toBeNull();
    expect(statFromSums(1, 70, 4900)).toEqual({ mean: 70, sd: 0 });
  });
});

describe("buildCell five-person rule", () => {
  const base: AggregateRow = { day_type: "all", dim_key: null, dim_value: null, participants: 5, rows: 5, final_s: 350, final_q: 24500 };

  it("drops a cell with four participants", () => {
    expect(buildCell({ ...base, participants: 4 })).toBeNull();
    expect(buildCell(base)?.participants).toBe(5);
  });

  it("hides an hour with fewer than five participants", () => {
    const cell = buildCell({ ...base, h3_p: 4, h3_n: 10, h3_s: 700, h3_q: 49000, h4_p: 5, h4_n: 5, h4_s: 350, h4_q: 24500 });
    expect(cell?.hourly[3]).toBeNull();
    expect(cell?.hourly[4]).toEqual({ mean: 70, sd: 0 });
  });
});

describe("weekly aggregation", () => {
  it("uses the 28 dates before the run", () => {
    expect(windowFor(TODAY)).toEqual({ from: "2026-11-09", to: "2026-12-06" });
  });

  it("publishes all / weekday / weekend cells with mean and sd", async () => {
    await insert(finalScores([60, 65, 70, 75, 80], { date: "2026-12-06" })); // Sunday
    const table = await publishBenchmark(env.DB, TODAY);
    expect(table).toMatchObject({ schema: 1, generatedAt: "2026-12-07", windowDays: 28, modelVersion: 6, minParticipants: 5 });
    const all = table.cells.find((c) => c.dayType === "all" && !c.lifestyle && !c.ageBand && !c.gender);
    expect(all?.participants).toBe(5);
    expect(all?.final).toEqual({ mean: 70, sd: 7.9 });
    expect(all?.hourly).toHaveLength(24);
    expect(all?.hourly[0]).toEqual({ mean: 70, sd: 7.9 });
    expect(all?.managedMin).toEqual({ mean: 80, sd: 0 });
    expect(table.cells.some((c) => c.dayType === "weekend")).toBe(true);
    expect(table.cells.some((c) => c.dayType === "weekday")).toBe(false);
    // Same lifestyle/age for all five → those breakdown cells exist too; gender "none" never forms a cell.
    expect(table.cells.find((c) => c.lifestyle === "worker")?.participants).toBe(5);
    expect(table.cells.some((c) => c.gender !== undefined)).toBe(false);
  });

  it("counts distinct participants, not days", async () => {
    const rows: DailyRow[] = [];
    for (let p = 1; p <= 4; p++) for (const d of ["2026-12-01", "2026-12-02", "2026-12-03"]) rows.push(row({ pid: pid(p), date: d }));
    await insert(rows);
    expect((await publishBenchmark(env.DB, TODAY)).cells).toEqual([]);
  });

  it("drops breakdown cells under five people while keeping the day-type cell", async () => {
    await insert(finalScores([70, 70, 70], { date: "2026-12-02", profile: { ageBand: "20s", gender: "female", lifestyle: "student" } }));
    await insert(finalScores([70, 70], { date: "2026-12-02" }, 10));
    const table = await publishBenchmark(env.DB, TODAY);
    expect(table.cells.map((c) => [c.dayType, c.lifestyle ?? c.ageBand ?? c.gender ?? null])).toEqual([
      ["all", null],
      ["weekday", null],
    ]);
  });

  it("excludes low coverage, imported, new users, other models and dates outside the window", async () => {
    await insert(finalScores([70, 70, 70, 70, 70], { date: "2026-12-02" }));
    const excluded = [
      { quality: { coveragePct: 79, imported: false } },
      { quality: { coveragePct: 100, imported: true } },
      { usagePeriod: "<7" },
      { device: { maker: "other", android: 14, model: 5, app: "1.0.3" } },
      { date: "2026-11-08" },
      { date: "2026-12-07" },
    ];
    let i = 100;
    for (const e of excluded) await insert(finalScores([10, 10, 10, 10, 10], e, (i += 10)));
    const all = (await publishBenchmark(env.DB, TODAY)).cells.find((c) => c.dayType === "all" && !c.lifestyle && !c.ageBand);
    expect(all?.participants).toBe(5);
    expect(all?.final).toEqual({ mean: 70, sd: 0 });
  });

  it("hides hours that fewer than five people reported", async () => {
    const rows = finalScores([70, 70, 70, 70, 70], { date: "2026-12-02" });
    rows.forEach((r, i) => {
      r.hourly = r.hourly.map((h, hour) => (hour === 3 && i === 0 ? null : h));
    });
    await insert(rows);
    const all = (await publishBenchmark(env.DB, TODAY)).cells[0];
    expect(all?.hourly[3]).toBeNull();
    expect(all?.hourly[4]).toEqual({ mean: 70, sd: 0 });
  });

  it("stays under 256 KB with every breakdown present", async () => {
    const ages = ["14-19", "20s", "30s", "40s", "50+"];
    const genders = ["male", "female"];
    const lifestyles = ["worker", "student", "other"];
    const rows: DailyRow[] = [];
    let p = 1;
    for (const date of ["2026-12-02", "2026-12-05"])
      for (const ageBand of ages)
        for (const gender of genders)
          for (const lifestyle of lifestyles)
            for (let k = 0; k < 5; k++) rows.push(row({ pid: pid(p++), date, profile: { ageBand, gender, lifestyle } }));
    await insert(rows);
    const table = await publishBenchmark(env.DB, TODAY);
    expect(table.cells).toHaveLength(3 * (1 + 3 + 5 + 2));
    const snap = await env.DB.prepare("SELECT body FROM snapshot").first<{ body: string }>();
    expect(new TextEncoder().encode(snap!.body).byteLength).toBeLessThan(MAX_TABLE_BYTES);
  });
});

describe("retention", () => {
  it("deletes rows older than 365 days", async () => {
    await insert([row({ date: "2025-12-06" }), row({ date: "2025-12-07" }), row({ date: "2026-12-06" })]);
    expect(await pruneOldRows(env.DB, TODAY)).toBe(1);
    const left = await env.DB.prepare("SELECT date FROM daily ORDER BY date").all<{ date: string }>();
    expect(left.results.map((r) => r.date)).toEqual(["2025-12-07", "2026-12-06"]);
  });
});
