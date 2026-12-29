import { useEffect, useMemo, useState } from 'react';
import { Search } from 'lucide-react';
import type { StringPair } from '../types';

export default function LocalizationView() {
  const [pairs, setPairs] = useState<StringPair[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [query, setQuery] = useState<string>('');

  useEffect(() => {
    fetch('/api/project/strings')
      .then((res) => res.json())
      .then((data) => setPairs(data.pairs || []))
      .finally(() => setLoading(false));
  }, []);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return pairs;
    return pairs.filter(
      (p) =>
        p.key.toLowerCase().includes(q) ||
        p.en.toLowerCase().includes(q) ||
        p.bn.toLowerCase().includes(q)
    );
  }, [pairs, query]);

  return (
    <div className="space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold text-slate-900 dark:text-slate-100">English & Bengali Localization</h2>
          <p className="text-sm text-slate-600 dark:text-slate-400">
            Live comparison parsed directly from <code className="font-mono text-xs">values/strings.xml</code> and <code className="font-mono text-xs">values-bn/strings.xml</code>.
          </p>
        </div>
        <div className="relative w-full sm:w-72">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search resource keys or text..."
            className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-900 text-slate-900 dark:text-slate-100 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-teal-600"
          />
        </div>
      </div>

      <div className="overflow-x-auto border border-slate-200 dark:border-slate-800 rounded-xl bg-white dark:bg-slate-900">
        {loading ? (
          <p className="p-6 text-sm text-slate-500 dark:text-slate-400">Loading localization XML resources...</p>
        ) : (
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-slate-200 dark:border-slate-800 text-xs text-slate-500 dark:text-slate-400">
                <th className="px-4 py-3 font-medium">Resource Key</th>
                <th className="px-4 py-3 font-medium">English (en)</th>
                <th className="px-4 py-3 font-medium">Bengali (bn · বাংলা)</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
              {filtered.map((pair) => (
                <tr key={pair.key} className="hover:bg-slate-50 dark:hover:bg-slate-800/40">
                  <td className="px-4 py-2.5 font-mono text-xs text-teal-700 dark:text-teal-400 whitespace-nowrap">{pair.key}</td>
                  <td className="px-4 py-2.5 text-slate-800 dark:text-slate-200">{pair.en}</td>
                  <td className="px-4 py-2.5 text-slate-800 dark:text-slate-200">{pair.bn}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
