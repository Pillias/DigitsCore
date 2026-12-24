import { describe, expect, it } from "vitest";
import { MAX_DELETE_PIDS, validateDaily, validateDelete } from "../src/validate";
import { NOW, pid, summary } from "./fixtures";

const ok = (s: unknown) => {
  const r = validateDaily(s, NOW);
  if (!r.ok) throw new Error(r.error);
  return r.value;
};
const err = (s: unknown) => {
  const r = validateDaily(s, NOW);
  return r.ok ? null : r.error;
};
const withScore = (patch: Record<string, unknown>) => summary({ score: { ...summary().score, ...patch } });

describe("validateDaily", () => {
  it("accepts the documented example", () => {
    const v = ok(summary());
    expect(v).toMatchObject({ pid: pid(1), date: "2026-12-06", dayType: "weekend", final: 72, modelVersion: 6, coveragePct: 96 });
    expect(v.hourly).toHaveLength(24);
  });

  it("keeps app use empty when an older app leaves it out", () => {
    expect(ok(summary())).toMatchObject({ appOpens: null, appMin: null, widget: null, widgetTaps: null });
  });

  it("accepts app use and rejects bad values", () => {
    const appUse = { opens: 3, min: 4, widget: true, widgetTaps: 1 };
    expect(ok(summary({ appUse }))).toMatchObject({ appOpens: 3, appMin: 4, widget: true, widgetTaps: 1 });
    expect(err(summary({ appUse: { ...appUse, opens: -1 } }))).toBe("invalid:appUse.opens");
    expect(err(summary({ appUse: { ...appUse, widget: "yes" } }))).toBe("invalid:appUse.widget");
    expect(err(summary({ appUse: "x" }))).toBe("invalid:appUse");
  });

  it("normalizes the pid to lower case", () => {
    expect(ok(summary({ pid: pid(0xabc).toUpperCase() })).pid).toBe(pid(0xabc));
  });

  it("rounds minutes to 10 so precise minutes are never stored", () => {
    const v = ok(summary({ managedMin: 84, screenMin: 255, longestRestMin: 3 }));
    expect([v.managedMin, v.screenMin, v.longestRestMin]).toEqual([80, 260, 0]);
  });

  it("drops unknown fields instead of storing them", () => {
    const v = ok(summary({ appName: "com.example", ip: "1.2.3.4", location: { lat: 1 } }));
    expect(Object.keys(v)).not.toContain("appName");
    expect(Object.keys(v)).not.toContain("ip");
    expect(Object.keys(v)).not.toContain("location");
  });

  it.each([
    ["schema", summary({ schema: 2 }), "invalid:schema"],
    ["non-v4 pid", summary({ pid: "3f0c0000-0000-1000-8000-000000000000" }), "invalid:pid"],
    ["impossible date", summary({ date: "2026-02-30", dayType: "weekday" }), "invalid:date"],
    ["too old date", summary({ date: "2026-11-29" }), "invalid:date"],
    ["future date", summary({ date: "2026-12-09" }), "invalid:date"],
    ["dayType mismatch", summary({ dayType: "weekday" }), "invalid:dayType"],
    ["ageBand", summary({ profile: { ageBand: "10s", gender: "none", lifestyle: "none" } }), "invalid:profile.ageBand"],
    ["score range", withScore({ final: 100 }), "invalid:score.final"],
    ["score order", withScore({ min: 90 }), "invalid:score"],
    ["hourly length", withScore({ hourly: new Array(23).fill(70) }), "invalid:score.hourly"],
    ["hourly all null", withScore({ hourly: new Array(24).fill(null) }), "invalid:score.hourly"],
    ["hourly value", withScore({ hourly: [...new Array(23).fill(70), 0] }), "invalid:score.hourly"],
    ["fractional unlocks", summary({ unlocks: 1.5 }), "invalid:unlocks"],
    ["screen over a day", summary({ screenMin: 1450 }), "invalid:screenMin"],
    ["string number", summary({ managedMin: "80" }), "invalid:managedMin"],
    ["usagePeriod", summary({ usagePeriod: "1y" }), "invalid:usagePeriod"],
    ["coverage", summary({ quality: { coveragePct: 101, imported: false } }), "invalid:quality.coveragePct"],
    ["imported type", summary({ quality: { coveragePct: 90, imported: "no" } }), "invalid:quality.imported"],
    ["maker", summary({ device: { maker: "SM-S921N", android: 15, model: 6, app: "1.1.0" } }), "invalid:device.maker"],
    ["app version", summary({ device: { maker: "other", android: 15, model: 6, app: "1.1 <script>" } }), "invalid:device.app"],
    ["array body", [], "invalid:body"],
  ])("rejects %s", (_name, input, code) => {
    expect(err(input)).toBe(code);
  });
});

describe("validateDelete", () => {
  it("accepts and de-duplicates IDs", () => {
    const r = validateDelete({ pids: [pid(1), pid(1).toUpperCase(), pid(2)] });
    expect(r).toEqual({ ok: true, value: [pid(1), pid(2)] });
  });

  it.each([
    ["empty", { pids: [] }],
    ["not uuid", { pids: ["abc"] }],
    ["too many", { pids: Array.from({ length: MAX_DELETE_PIDS + 1 }, (_, i) => pid(i)) }],
    ["missing", {}],
  ])("rejects %s", (_name, input) => {
    expect(validateDelete(input).ok).toBe(false);
  });
});
