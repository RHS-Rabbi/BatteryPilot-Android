import { useEffect, useState } from 'react';
import { Check, Copy, Download } from 'lucide-react';

const CHECKLIST_KEY = 'batterypilot_qa_checklist_v1';

const testItems = [
  { id: 'design-cap', label: 'Verify or manually enter your phone’s official design capacity (mAh) in the Health tab.' },
  { id: 'idle-1h', label: 'Run 1-hour screen-off idle test and verify zero wake locks in dumpsys batterystats.' },
  { id: 'normal-1h', label: 'Use phone normally for 1 hour; confirm no background polling or battery drain spike.' },
  { id: 'overnight-8h', label: 'Complete 8-hour Overnight Drain Test and compare enabled vs disabled monitoring.' },
  { id: 'charge-session', label: 'Charge 25% → 85%; verify charging alert fires once and session saves to Room DB.' },
  { id: 'graphs-perf', label: 'Open Statistics charts across Last 7 / 30 Days and verify smooth rendering.' },
  { id: 'bn-locale', label: 'Switch language to বাংলা (Bengali) and verify all tabs, labels, and widgets.' },
  { id: 'exports', label: 'Export PDF report, CSV data, and JSON backup via Android Share Sheet.' },
];

const commands = [
  { label: 'Generate Gradle Wrapper (optional, CLI only)', cmd: 'gradle wrapper --gradle-version 8.11.1' },
  { label: 'Build Debug APK', cmd: './gradlew assembleDebug' },
  { label: 'Install on Connected Device', cmd: 'adb install -r app/build/outputs/apk/debug/app-debug.apk' },
  { label: 'Run Unit Tests', cmd: './gradlew testDebugUnitTest' },
  {
    label: 'Generate Release Keystore (local only)',
    cmd: 'keytool -genkey -v -keystore batterypilot-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias batterypilot',
  },
];

export default function BuildGuide() {
  const [checked, setChecked] = useState<Record<string, boolean>>(() => {
    try {
      const saved = localStorage.getItem(CHECKLIST_KEY);
      return saved ? JSON.parse(saved) : {};
    } catch {
      return {};
    }
  });
  const [copiedIdx, setCopiedIdx] = useState<number | null>(null);

  useEffect(() => {
    try {
      localStorage.setItem(CHECKLIST_KEY, JSON.stringify(checked));
    } catch {
      // Ignore storage quota errors
    }
  }, [checked]);

  const toggle = (id: string) => {
    setChecked((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  const copyCmd = async (cmd: string, idx: number) => {
    try {
      await navigator.clipboard.writeText(cmd);
      setCopiedIdx(idx);
      setTimeout(() => setCopiedIdx(null), 1500);
    } catch {
      setCopiedIdx(null);
    }
  };

  const doneCount = testItems.filter((t) => checked[t.id]).length;

  return (
    <div className="space-y-8">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div className="space-y-1">
          <h2 className="text-xl font-semibold text-slate-900 dark:text-slate-100">Android Studio Build & Real-Device Testing</h2>
          <p className="text-sm text-slate-600 dark:text-slate-400">
            This container runs Node.js only (no JDK or Android SDK). Download the ZIP and open the folder in Android Studio Ladybug (2024.2+) with JDK 17 and SDK 35.
          </p>
        </div>
        <a
          href="/api/project/download"
          className="inline-flex items-center gap-2 px-4 py-2 text-sm font-medium text-white bg-teal-700 hover:bg-teal-800 dark:bg-teal-500 dark:text-slate-950 dark:hover:bg-teal-400 rounded-lg transition-colors whitespace-nowrap shrink-0 self-start sm:self-auto"
        >
          <Download className="w-4 h-4" />
          Download ZIP
        </a>
      </div>

      {/* Fastest option: Build APK in the cloud without Android Studio */}
      <section className="rounded-xl border border-teal-200 dark:border-teal-900/70 bg-teal-50/60 dark:bg-teal-950/30 p-6 space-y-3">
        <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
          Automated Debug & Signed Release APKs (GitHub Actions)
        </h3>
        <p className="text-sm text-slate-700 dark:text-slate-300 leading-relaxed">
          <code className="font-mono text-xs">.github/workflows/build-apk.yml</code> runs unit tests, builds a universal Debug APK on every push, and publishes a <strong>signed universal Release APK</strong> to GitHub Releases whenever you push a version tag (e.g. <code className="font-mono text-xs">v1.0.0</code>).
        </p>
        <ol className="list-decimal list-inside text-sm text-slate-700 dark:text-slate-300 space-y-1.5">
          <li>Download & extract the ZIP and push all files (including <code className="font-mono text-xs">.github/</code>) to GitHub.</li>
          <li>Add 4 secrets under <strong>Settings → Secrets and variables → Actions</strong> (never commit keystores): <code className="font-mono text-xs">KEYSTORE_BASE64</code>, <code className="font-mono text-xs">KEYSTORE_PASSWORD</code>, <code className="font-mono text-xs">KEY_ALIAS</code>, <code className="font-mono text-xs">KEY_PASSWORD</code>.</li>
          <li>Push a tag (<code className="font-mono text-xs">git tag v1.0.0 && git push origin v1.0.0</code>) — the signed universal APK attaches automatically to <strong>Releases</strong>.</li>
        </ol>
      </section>

      {/* CLI commands */}
      <section className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 divide-y divide-slate-200 dark:divide-slate-800">
        {commands.map((item, idx) => (
          <div key={item.label} className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div className="space-y-1 min-w-0">
              <p className="text-xs font-medium text-slate-500 dark:text-slate-400">{item.label}</p>
              <code className="block text-xs font-mono text-slate-900 dark:text-slate-100 overflow-x-auto whitespace-nowrap">
                {item.cmd}
              </code>
            </div>
            <button
              type="button"
              onClick={() => copyCmd(item.cmd, idx)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-800 whitespace-nowrap shrink-0 self-start sm:self-center"
            >
              {copiedIdx === idx ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
              {copiedIdx === idx ? 'Copied' : 'Copy'}
            </button>
          </div>
        ))}
      </section>

      {/* Interactive All-Device & Battery Efficiency checklist */}
      <section className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-6 space-y-4">
        <div className="flex items-center justify-between gap-2">
          <div>
            <h3 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
              All Android Devices & Battery Efficiency Test Checklist
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400">Progress is saved locally in your browser.</p>
          </div>
          <span className="font-mono text-xs tabular-nums text-teal-700 dark:text-teal-400">
            {doneCount} / {testItems.length}
          </span>
        </div>

        <div className="divide-y divide-slate-200 dark:divide-slate-800">
          {testItems.map((item) => {
            const isDone = Boolean(checked[item.id]);
            return (
              <label
                key={item.id}
                className="flex items-start gap-3 py-3 cursor-pointer select-none"
              >
                <input
                  type="checkbox"
                  checked={isDone}
                  onChange={() => toggle(item.id)}
                  className="mt-1 h-4 w-4 rounded border-slate-300 dark:border-slate-600 text-teal-700 focus:ring-teal-600"
                />
                <span className={`text-sm ${isDone ? 'line-through text-slate-400 dark:text-slate-500' : 'text-slate-800 dark:text-slate-200'}`}>
                  {item.label}
                </span>
              </label>
            );
          })}
        </div>
      </section>
    </div>
  );
}
