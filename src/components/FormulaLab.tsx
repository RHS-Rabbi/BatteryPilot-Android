import { useMemo, useState } from 'react';

export default function FormulaLab() {
  // User-input calculator inputs (explicitly NOT fake device telemetry)
  const [designMah, setDesignMah] = useState<number>(4000);
  const [estimatedMah, setEstimatedMah] = useState<number>(3480);
  const [validSessions, setValidSessions] = useState<number>(3);
  const [totalGainPct, setTotalGainPct] = useState<number>(125);
  const [overnightStart, setOvernightStart] = useState<number>(85);
  const [overnightEnd, setOvernightEnd] = useState<number>(79);
  const [overnightHours, setOvernightHours] = useState<number>(7);
  const [cumulativeChargedPct, setCumulativeChargedPct] = useState<number>(245);
  const [rawCurrentMa, setRawCurrentMa] = useState<number>(-2850);
  const [voltageMv, setVoltageMv] = useState<number>(4200);
  const [isCharging, setIsCharging] = useState<boolean>(true);

  const metrics = useMemo(() => {
    const healthPct = designMah > 0 ? Math.min(120, Math.max(0, (estimatedMah / designMah) * 100)) : 0;
    const degradationPct = Math.max(0, 100 - healthPct);
    let confidence = 'INSUFFICIENT_DATA';
    if (validSessions >= 5 && totalGainPct >= 180) confidence = 'HIGH';
    else if (validSessions >= 2 && totalGainPct >= 60) confidence = 'MEDIUM';
    else if (validSessions >= 1 && totalGainPct >= 15) confidence = 'LOW';

    const lostPct = Math.max(0, overnightStart - overnightEnd);
    const drainPerHour = overnightHours > 0 ? lostPct / overnightHours : 0;
    const equivCycles = Math.max(0, cumulativeChargedPct) / 100;

    // Mirror CurrentPolarityResolver
    const normalizedMag = Math.abs(rawCurrentMa);
    const signedMa = isCharging ? normalizedMag : -normalizedMag;
    const powerW = (normalizedMag / 1000) * (voltageMv / 1000);
    const speed = powerW < 7.5 ? 'SLOW' : powerW < 18 ? 'NORMAL' : powerW < 35 ? 'FAST' : 'ULTRA_FAST';

    return { healthPct, degradationPct, confidence, lostPct, drainPerHour, equivCycles, signedMa, powerW, speed };
  }, [designMah, estimatedMah, validSessions, totalGainPct, overnightStart, overnightEnd, overnightHours, cumulativeChargedPct, rawCurrentMa, voltageMv, isCharging]);

  return (
    <div className="space-y-8">
      <div className="space-y-1">
        <h2 className="text-xl font-semibold text-slate-900 dark:text-slate-100">Kotlin Formula Verification Lab</h2>
        <p className="text-sm text-slate-600 dark:text-slate-400">
          Enter hypothetical test numbers to verify the exact equations implemented in <code className="font-mono text-xs">BatteryCalculators.kt</code> and <code className="font-mono text-xs">CurrentPolarityResolver.kt</code>. These are user inputs—not live phone readings.
        </p>
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        {/* Battery Health & Confidence */}
        <section className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-6 space-y-5">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">1. Battery Health & Confidence Tier</h3>
            <span className="font-mono text-xs text-teal-700 dark:text-teal-400">{metrics.confidence}</span>
          </div>

          <div className="grid grid-cols-2 gap-4 text-sm">
            <label className="space-y-1">
              <span className="text-xs text-slate-500 dark:text-slate-400">Design Capacity (mAh)</span>
              <input
                type="number"
                value={designMah}
                onChange={(e) => setDesignMah(Number(e.target.value) || 0)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-slate-950 font-mono tabular-nums text-slate-900 dark:text-slate-100"
              />
            </label>
            <label className="space-y-1">
              <span className="text-xs text-slate-500 dark:text-slate-400">Estimated Full Capacity (mAh)</span>
              <input
                type="number"
                value={estimatedMah}
                onChange={(e) => setEstimatedMah(Number(e.target.value) || 0)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-slate-950 font-mono tabular-nums text-slate-900 dark:text-slate-100"
              />
            </label>
            <label className="space-y-1">
              <span className="text-xs text-slate-500 dark:text-slate-400">Valid Sessions (≥15%, ≥15m)</span>
              <input
                type="number"
                min={0}
                value={validSessions}
                onChange={(e) => setValidSessions(Number(e.target.value) || 0)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-slate-950 font-mono tabular-nums text-slate-900 dark:text-slate-100"
              />
            </label>
            <label className="space-y-1">
              <span className="text-xs text-slate-500 dark:text-slate-400">Total Analyzed Gain (%)</span>
              <input
                type="number"
                min={0}
                value={totalGainPct}
                onChange={(e) => setTotalGainPct(Number(e.target.value) || 0)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-slate-950 font-mono tabular-nums text-slate-900 dark:text-slate-100"
              />
            </label>
          </div>

          <div className="pt-4 border-t border-slate-200 dark:border-slate-800 grid grid-cols-2 gap-4">
            <div>
              <p className="text-xs text-slate-500 dark:text-slate-400">Health Estimate</p>
              <p className="text-2xl font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100">
                {metrics.healthPct.toFixed(1)}%
              </p>
            </div>
            <div>
              <p className="text-xs text-slate-500 dark:text-slate-400">Estimated Degradation</p>
              <p className="text-2xl font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100">
                {metrics.degradationPct.toFixed(1)}%
              </p>
            </div>
          </div>
        </section>

        {/* Overnight Drain & Cycle Calculator */}
        <section className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-6 space-y-5">
          <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">2. Overnight Drain & Equivalent Cycles</h3>

          <div className="grid grid-cols-3 gap-3 text-sm">
            <label className="space-y-1">
              <span className="text-xs text-slate-500 dark:text-slate-400">Start (%)</span>
              <input
                type="number"
                value={overnightStart}
                onChange={(e) => setOvernightStart(Number(e.target.value) || 0)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-slate-950 font-mono tabular-nums text-slate-900 dark:text-slate-100"
              />
            </label>
            <label className="space-y-1">
              <span className="text-xs text-slate-500 dark:text-slate-400">End (%)</span>
              <input
                type="number"
                value={overnightEnd}
                onChange={(e) => setOvernightEnd(Number(e.target.value) || 0)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-slate-950 font-mono tabular-nums text-slate-900 dark:text-slate-100"
              />
            </label>
            <label className="space-y-1">
              <span className="text-xs text-slate-500 dark:text-slate-400">Hours</span>
              <input
                type="number"
                step="0.5"
                min={0.5}
                value={overnightHours}
                onChange={(e) => setOvernightHours(Number(e.target.value) || 0)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-slate-950 font-mono tabular-nums text-slate-900 dark:text-slate-100"
              />
            </label>
          </div>

          <label className="block space-y-1">
            <span className="text-xs text-slate-500 dark:text-slate-400">Cumulative Charged Percentage (partial charges summed)</span>
            <input
              type="number"
              min={0}
              value={cumulativeChargedPct}
              onChange={(e) => setCumulativeChargedPct(Number(e.target.value) || 0)}
              className="w-full px-3 py-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-slate-950 font-mono tabular-nums text-slate-900 dark:text-slate-100"
            />
          </label>

          <div className="pt-4 border-t border-slate-200 dark:border-slate-800 grid grid-cols-3 gap-4">
            <div>
              <p className="text-xs text-slate-500 dark:text-slate-400">Total Drain</p>
              <p className="text-2xl font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100">{metrics.lostPct}%</p>
            </div>
            <div>
              <p className="text-xs text-slate-500 dark:text-slate-400">Avg Drain / Hr</p>
              <p className="text-2xl font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100">{metrics.drainPerHour.toFixed(2)}%</p>
            </div>
            <div>
              <p className="text-xs text-slate-500 dark:text-slate-400">Eq. Cycles</p>
              <p className="text-2xl font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100">{metrics.equivCycles.toFixed(2)}</p>
            </div>
          </div>
        </section>

        {/* OEM Current Sign & Power Resolver */}
        <section className="lg:col-span-2 rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-6 space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">3. OEM Current Polarity & Charging Power Resolver</h3>
            <span className="font-mono text-xs text-teal-700 dark:text-teal-400">Speed Class: {metrics.speed}</span>
          </div>
          <div className="grid gap-4 sm:grid-cols-3">
            <label className="space-y-1">
              <span className="text-xs text-slate-500 dark:text-slate-400">Raw OEM Current (mA, sign may be inverted)</span>
              <input
                type="number"
                value={rawCurrentMa}
                onChange={(e) => setRawCurrentMa(Number(e.target.value) || 0)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-slate-950 font-mono tabular-nums text-slate-900 dark:text-slate-100"
              />
            </label>
            <label className="space-y-1">
              <span className="text-xs text-slate-500 dark:text-slate-400">Voltage (mV)</span>
              <input
                type="number"
                value={voltageMv}
                onChange={(e) => setVoltageMv(Number(e.target.value) || 0)}
                className="w-full px-3 py-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-slate-950 font-mono tabular-nums text-slate-900 dark:text-slate-100"
              />
            </label>
            <div className="flex flex-col justify-end">
              <div className="flex gap-1 p-1 rounded-lg bg-slate-100 dark:bg-slate-800">
                <button
                  type="button"
                  onClick={() => setIsCharging(true)}
                  className={`flex-1 py-1.5 text-xs font-medium rounded-md transition-colors ${isCharging ? 'bg-white dark:bg-slate-950 text-slate-900 dark:text-slate-100' : 'text-slate-500 dark:text-slate-400'}`}
                >
                  Charging
                </button>
                <button
                  type="button"
                  onClick={() => setIsCharging(false)}
                  className={`flex-1 py-1.5 text-xs font-medium rounded-md transition-colors ${!isCharging ? 'bg-white dark:bg-slate-950 text-slate-900 dark:text-slate-100' : 'text-slate-500 dark:text-slate-400'}`}
                >
                  Discharging
                </button>
              </div>
            </div>
          </div>
          <div className="pt-4 border-t border-slate-200 dark:border-slate-800 flex flex-wrap gap-8">
            <div>
              <p className="text-xs text-slate-500 dark:text-slate-400">Normalized Signed Current</p>
              <p className="text-xl font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100">
                {metrics.signedMa > 0 ? `+${metrics.signedMa}` : metrics.signedMa} mA
              </p>
            </div>
            <div>
              <p className="text-xs text-slate-500 dark:text-slate-400">Calculated Power</p>
              <p className="text-xl font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100">
                {metrics.powerW.toFixed(2)} W
              </p>
            </div>
          </div>
        </section>
      </div>
    </div>
  );
}
