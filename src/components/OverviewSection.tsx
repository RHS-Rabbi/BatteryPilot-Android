import { ArrowRight, Download, Shield, BatteryCharging, Cpu, FileCode2 } from 'lucide-react';
import type { HubSection, ProjectTreeResponse } from '../types';

interface OverviewSectionProps {
  tree: ProjectTreeResponse | null;
  onNavigate: (section: HubSection, filePath?: string) => void;
}

const architectureRows = [
  {
    layer: 'UI & Navigation',
    pkg: 'presentation/',
    desc: 'Material 3 Jetpack Compose screens (Light, Dark, AMOLED Black) with onboarding, liquid wave charging ring, smooth number transitions, and 240 ms chart/screen animations that pause when hidden.',
  },
  {
    layer: 'Domain Logic',
    pkg: 'domain/',
    desc: 'Pure Kotlin models, repository contracts, health weighting, Deep Sleep % & drain analysis, temperature stats, and transparent diagnosis rules.',
  },
  {
    layer: 'Persistence',
    pkg: 'data/',
    desc: 'Room Database v2 (5 indexed entities including charger/cable tests), DataStore Preferences, and native PdfDocument / CSV / JSON export.',
  },
  {
    layer: 'Battery & Monitoring',
    pkg: 'service/',
    desc: 'Optional event-driven foreground service (live mA/W/temp notification, zero wake locks), Quick Settings tile, repeating charge-limit alarm, Screen-Time reader, and manual current calibration.',
  },
  {
    layer: 'Widgets & Utilities',
    pkg: 'widget/ · util/',
    desc: 'Four event-updated home screen widgets, unit/polarity auto-detection & calibration calculators, formatters, and JUnit tests.',
  },
];

const efficiencyRules = [
  {
    title: 'Zero Continuous Polling',
    detail: 'No infinite loops, wake locks, or persistent foreground services. Subscribes strictly to ACTION_BATTERY_CHANGED and power connection broadcasts.',
  },
  {
    title: 'Smart Sampling Guards',
    detail: 'Skips redundant Room writes unless battery level, status, plug state, temperature (≥0.8 °C), or voltage (≥40 mV) meaningfully shifts.',
  },
  {
    title: 'Offline & Zero Tracking',
    detail: 'Declares no INTERNET permission. Zero Firebase, ads, analytics, login flows, or background network calls.',
  },
  {
    title: 'All Android Devices Supported',
    detail: 'Works on Android 8.0+ (API 26+) across Samsung, Xiaomi/Redmi/POCO, OnePlus, Realme/Oppo, Vivo, Pixel, and Motorola. Automatically normalizes OEM current signs, mA/µA units, and dual-cell batteries.',
  },
];

export default function OverviewSection({ tree, onNavigate }: OverviewSectionProps) {
  const formatKb = (bytes: number) => `${(bytes / 1024).toFixed(1)} KB`;

  return (
    <div className="space-y-12">
      {/* Hero */}
      <section className="grid gap-10 lg:grid-cols-12 items-stretch pt-2">
        <div className="lg:col-span-7 flex flex-col justify-between space-y-6">
          <div className="space-y-4">
            <p className="text-xs font-medium text-teal-700 dark:text-teal-400">
              Native Kotlin · Jetpack Compose · Material 3 · API 26–35
            </p>
            <h1 className="text-3xl sm:text-5xl font-bold tracking-tight text-slate-900 dark:text-slate-100 leading-tight">
              BatteryPilot native Android project, ready for Android Studio.
            </h1>
            <p className="text-base text-slate-600 dark:text-slate-400 max-w-2xl leading-relaxed">
              This is a complete, offline-first Kotlin Android codebase built as a privacy-focused alternative to AccuBattery. Because this web workspace does not include Java or the Android SDK to compile APKs directly, use this hub to inspect every source file, test the exact estimation formulas, review English and Bengali translations, and download the full project ZIP.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3 pt-2">
            <a
              href="/api/project/download"
              className="inline-flex items-center gap-2 px-5 py-2.5 text-sm font-medium text-white bg-teal-700 hover:bg-teal-800 dark:bg-teal-500 dark:text-slate-950 dark:hover:bg-teal-400 rounded-lg transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="w-4 h-4" />
              Download Android Project (.zip)
            </a>
            <button
              type="button"
              onClick={() => onNavigate('source', 'README.md')}
              className="inline-flex items-center gap-2 px-5 py-2.5 text-sm font-medium text-slate-800 dark:text-slate-200 bg-white dark:bg-slate-900 border border-slate-300 dark:border-slate-700 hover:bg-slate-50 dark:hover:bg-slate-800 rounded-lg transition-colors whitespace-nowrap shrink-0"
            >
              Browse Kotlin Source
              <ArrowRight className="w-4 h-4" />
            </button>
          </div>
        </div>

        {/* Architectural summary panel (single elevation, no fake live telemetry) */}
        <div className="lg:col-span-5 rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-6 flex flex-col justify-between">
          <div className="space-y-4">
            <h2 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
              Verified Android Manifest & Capabilities
            </h2>
            <dl className="divide-y divide-slate-200 dark:divide-slate-800 text-sm">
              <div className="flex justify-between py-2.5">
                <dt className="text-slate-500 dark:text-slate-400">Package Name</dt>
                <dd className="font-mono text-xs text-slate-900 dark:text-slate-100">com.batterypilot.app</dd>
              </div>
              <div className="flex justify-between py-2.5">
                <dt className="text-slate-500 dark:text-slate-400">SDK Compatibility</dt>
                <dd className="font-mono text-xs tabular-nums text-slate-900 dark:text-slate-100">minSdk 26 · targetSdk 35</dd>
              </div>
              <div className="flex justify-between py-2.5">
                <dt className="text-slate-500 dark:text-slate-400">INTERNET Permission</dt>
                <dd className="font-mono text-xs font-medium text-teal-700 dark:text-teal-400">Not declared (Offline)</dd>
              </div>
              <div className="flex justify-between py-2.5">
                <dt className="text-slate-500 dark:text-slate-400">Database & Storage</dt>
                <dd className="font-mono text-xs text-slate-900 dark:text-slate-100">Room v2 · DataStore 1.1.1</dd>
              </div>
              <div className="flex justify-between py-2.5">
                <dt className="text-slate-500 dark:text-slate-400">License & Release</dt>
                <dd className="text-slate-900 dark:text-slate-100 text-xs">MIT · Signed GitHub Releases</dd>
              </div>
            </dl>
          </div>
          <p className="text-xs text-slate-500 dark:text-slate-400 pt-4 border-t border-slate-200 dark:border-slate-800">
            All hardware readings inside the Android app come directly from Android BatteryManager APIs and are labeled Measured, Estimated, Manual, or Unavailable.
          </p>
        </div>
      </section>

      {/* Real project file metrics strip */}
      <section className="grid grid-cols-2 lg:grid-cols-4 border-y border-slate-200 dark:border-slate-800 divide-y lg:divide-y-0 lg:divide-x divide-slate-200 dark:divide-slate-800">
        <div className="py-5 pr-6">
          <p className="text-xs text-slate-500 dark:text-slate-400">Total Project Files</p>
          <p className="mt-1 text-2xl font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100">
            {tree ? tree.fileCount : '--'}
          </p>
        </div>
        <div className="py-5 lg:px-6">
          <p className="text-xs text-slate-500 dark:text-slate-400">Kotlin Source Files</p>
          <p className="mt-1 text-2xl font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100">
            {tree ? tree.kotlinFiles : '--'}
          </p>
        </div>
        <div className="py-5 pr-6 lg:px-6">
          <p className="text-xs text-slate-500 dark:text-slate-400">Lines of Code & Config</p>
          <p className="mt-1 text-2xl font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100">
            {tree ? tree.totalLines.toLocaleString() : '--'}
          </p>
        </div>
        <div className="py-5 lg:pl-6">
          <p className="text-xs text-slate-500 dark:text-slate-400">Uncompressed Source Size</p>
          <p className="mt-1 text-2xl font-bold font-mono tabular-nums text-slate-900 dark:text-slate-100">
            {tree ? formatKb(tree.totalBytes) : '--'}
          </p>
        </div>
      </section>

      {/* Clean Architecture table */}
      <section className="space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-2">
          <div>
            <h2 className="text-xl font-semibold text-slate-900 dark:text-slate-100">Clean Architecture Package Map</h2>
            <p className="text-sm text-slate-600 dark:text-slate-400">
              Organized under <code className="font-mono text-xs">android/app/src/main/java/com/batterypilot/app/</code>
            </p>
          </div>
          <button
            type="button"
            onClick={() => onNavigate('source')}
            className="text-sm font-medium text-teal-700 dark:text-teal-400 hover:underline self-start sm:self-auto"
          >
            Inspect all files
          </button>
        </div>

        <div className="overflow-x-auto border border-slate-200 dark:border-slate-800 rounded-xl bg-white dark:bg-slate-900">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-slate-200 dark:border-slate-800 text-xs text-slate-500 dark:text-slate-400">
                <th className="px-5 py-3 font-medium">Layer</th>
                <th className="px-5 py-3 font-medium">Packages</th>
                <th className="px-5 py-3 font-medium">Responsibilities</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
              {architectureRows.map((row) => (
                <tr key={row.layer} className="hover:bg-slate-50 dark:hover:bg-slate-800/40 transition-colors">
                  <td className="px-5 py-3.5 font-medium text-slate-900 dark:text-slate-100 whitespace-nowrap">{row.layer}</td>
                  <td className="px-5 py-3.5 font-mono text-xs text-teal-700 dark:text-teal-400 whitespace-nowrap">{row.pkg}</td>
                  <td className="px-5 py-3.5 text-slate-600 dark:text-slate-400">{row.desc}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {/* Efficiency & Privacy principles */}
      <section className="grid gap-6 md:grid-cols-2">
        {efficiencyRules.map((item, idx) => {
          const Icon = idx === 0 ? Cpu : idx === 1 ? BatteryCharging : idx === 2 ? Shield : FileCode2;
          return (
            <div key={item.title} className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-5 space-y-2">
              <div className="flex items-center gap-2.5 text-slate-900 dark:text-slate-100">
                <Icon className="w-4 h-4 text-teal-700 dark:text-teal-400 shrink-0" />
                <h3 className="font-semibold text-sm">{item.title}</h3>
              </div>
              <p className="text-sm text-slate-600 dark:text-slate-400 leading-relaxed">{item.detail}</p>
            </div>
          );
        })}
      </section>
    </div>
  );
}
