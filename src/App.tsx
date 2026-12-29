import { useEffect, useState } from 'react';
import { Download, Moon, Sun } from 'lucide-react';
import type { HubSection, ProjectTreeResponse } from './types';
import OverviewSection from './components/OverviewSection';
import SourceExplorer from './components/SourceExplorer';
import FormulaLab from './components/FormulaLab';
import LocalizationView from './components/LocalizationView';
import BuildGuide from './components/BuildGuide';

const NAV_ITEMS: Array<{ id: HubSection; label: string }> = [
  { id: 'overview', label: 'Overview' },
  { id: 'source', label: 'Source Code' },
  { id: 'lab', label: 'Formula Lab' },
  { id: 'localization', label: 'Localization' },
  { id: 'build', label: 'Build Guide' },
];

export default function App() {
  const [section, setSection] = useState<HubSection>('overview');
  const [initialFilePath, setInitialFilePath] = useState<string | null>(null);
  const [tree, setTree] = useState<ProjectTreeResponse | null>(null);
  const [darkMode, setDarkMode] = useState<boolean>(() => {
    try {
      return localStorage.getItem('bp_hub_theme') === 'dark';
    } catch {
      return false;
    }
  });

  useEffect(() => {
    const root = document.documentElement;
    if (darkMode) root.classList.add('dark');
    else root.classList.remove('dark');
    try {
      localStorage.setItem('bp_hub_theme', darkMode ? 'dark' : 'light');
    } catch {
      // Ignore storage errors
    }
  }, [darkMode]);

  useEffect(() => {
    fetch('/api/project/tree')
      .then((res) => res.json())
      .then((data) => setTree(data))
      .catch(() => setTree(null));
  }, []);

  const handleNavigate = (target: HubSection, filePath?: string) => {
    if (filePath) setInitialFilePath(filePath);
    setSection(target);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  return (
    <div className="min-h-screen bg-slate-50 dark:bg-slate-950 text-slate-900 dark:text-slate-100 transition-colors">
      {/* Strict 3-zone Top Bar Contract */}
      <header className="sticky top-0 z-20 border-b border-slate-200 dark:border-slate-800 bg-white/95 dark:bg-slate-950/95 backdrop-blur">
        <div className="max-w-7xl mx-auto px-6 h-16 flex items-center justify-between gap-8">
          {/* Zone 1: Single wordmark */}
          <button
            type="button"
            onClick={() => handleNavigate('overview')}
            className="text-lg font-bold tracking-tight text-slate-900 dark:text-slate-100 whitespace-nowrap shrink-0"
          >
            BatteryPilot
          </button>

          {/* Zone 2: 5 concise single-line nav links */}
          <nav className="hidden md:flex items-center gap-6 text-sm font-medium">
            {NAV_ITEMS.map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => handleNavigate(item.id)}
                className={`whitespace-nowrap shrink-0 py-1 transition-colors border-b-2 ${
                  section === item.id
                    ? 'border-teal-700 dark:border-teal-400 text-slate-900 dark:text-slate-100'
                    : 'border-transparent text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-slate-100'
                }`}
              >
                {item.label}
              </button>
            ))}
          </nav>

          {/* Zone 3: 1 primary action */}
          <a
            href="/api/project/download"
            className="inline-flex items-center gap-2 px-4 py-2 text-xs font-medium text-white bg-slate-900 hover:bg-slate-800 dark:bg-teal-500 dark:text-slate-950 dark:hover:bg-teal-400 rounded-lg transition-colors whitespace-nowrap shrink-0"
          >
            <Download className="w-3.5 h-3.5" />
            Download ZIP
          </a>
        </div>
      </header>

      {/* Mobile section navigation + Workspace toolbar with theme toggle */}
      <div className="border-b border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900/50">
        <div className="max-w-7xl mx-auto px-6 py-2.5 flex items-center justify-between gap-4">
          <div className="flex md:hidden items-center gap-2 overflow-x-auto">
            {NAV_ITEMS.map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => handleNavigate(item.id)}
                className={`px-3 py-1.5 text-xs font-medium rounded-md whitespace-nowrap shrink-0 ${
                  section === item.id
                    ? 'bg-teal-700 text-white dark:bg-teal-500 dark:text-slate-950'
                    : 'text-slate-600 dark:text-slate-400'
                }`}
              >
                {item.label}
              </button>
            ))}
          </div>
          <p className="hidden md:block text-xs text-slate-500 dark:text-slate-400">
            Companion workspace for native Android Studio project · Zero fake telemetry · Offline Kotlin source
          </p>
          <button
            type="button"
            onClick={() => setDarkMode((prev) => !prev)}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-800 transition-colors whitespace-nowrap shrink-0"
          >
            {darkMode ? <Sun className="w-3.5 h-3.5" /> : <Moon className="w-3.5 h-3.5" />}
            {darkMode ? 'Light Mode' : 'Dark Mode'}
          </button>
        </div>
      </div>

      {/* Main Content */}
      <main className="max-w-7xl mx-auto px-6 py-10">
        {section === 'overview' && <OverviewSection tree={tree} onNavigate={handleNavigate} />}
        {section === 'source' && <SourceExplorer files={tree?.files || []} initialPath={initialFilePath} />}
        {section === 'lab' && <FormulaLab />}
        {section === 'localization' && <LocalizationView />}
        {section === 'build' && <BuildGuide />}
      </main>

      {/* Quiet Footer */}
      <footer className="border-t border-slate-200 dark:border-slate-800 mt-12">
        <div className="max-w-7xl mx-auto px-6 py-6 flex flex-col sm:flex-row items-center justify-between gap-2 text-xs text-slate-500 dark:text-slate-400">
          <span>BatteryPilot – Smart Battery Health Monitor</span>
          <span>Offline-first native Kotlin project · Open source Apache-2.0 compatible architecture</span>
        </div>
      </footer>
    </div>
  );
}
