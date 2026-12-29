import { useEffect, useMemo, useState } from 'react';
import { Check, Copy, Download, FileText, Search } from 'lucide-react';
import type { ProjectFileEntry } from '../types';

interface SourceExplorerProps {
  files: ProjectFileEntry[];
  initialPath?: string | null;
}

export default function SourceExplorer({ files, initialPath }: SourceExplorerProps) {
  const [selectedPath, setSelectedPath] = useState<string>(initialPath || 'app/src/main/java/com/batterypilot/app/service/battery/BatteryManagerReader.kt');
  const [categoryFilter, setCategoryFilter] = useState<string>('All');
  const [search, setSearch] = useState<string>('');
  const [content, setContent] = useState<string>('');
  const [loading, setLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [copied, setCopied] = useState<boolean>(false);

  useEffect(() => {
    if (initialPath) {
      setSelectedPath(initialPath);
    }
  }, [initialPath]);

  const categories = useMemo(() => {
    const set = new Set(files.map((f) => f.category));
    return ['All', ...Array.from(set).sort()];
  }, [files]);

  const filteredFiles = useMemo(() => {
    return files.filter((f) => {
      const catMatch = categoryFilter === 'All' || f.category === categoryFilter;
      const queryMatch =
        !search.trim() ||
        f.path.toLowerCase().includes(search.toLowerCase()) ||
        f.name.toLowerCase().includes(search.toLowerCase());
      return catMatch && queryMatch;
    });
  }, [files, categoryFilter, search]);

  useEffect(() => {
    if (!selectedPath) return;
    let active = true;
    setLoading(true);
    setError(null);
    fetch(`/api/project/file?path=${encodeURIComponent(selectedPath)}`)
      .then((res) => {
        if (!res.ok) throw new Error('Unable to load selected file.');
        return res.json();
      })
      .then((data) => {
        if (active) setContent(data.content || '');
      })
      .catch((err) => {
        if (active) setError(err instanceof Error ? err.message : 'Failed to load file.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [selectedPath]);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(content);
      setCopied(true);
      setTimeout(() => setCopied(false), 1600);
    } catch {
      setCopied(false);
    }
  };

  const handleDownloadSingle = () => {
    const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = selectedPath.split('/').pop() || 'source.txt';
    a.click();
    URL.revokeObjectURL(url);
  };

  const lines = content.split('\n');

  return (
    <div className="space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold text-slate-900 dark:text-slate-100">Source Code Explorer</h2>
          <p className="text-sm text-slate-600 dark:text-slate-400">
            Browse every real Kotlin, XML, Gradle, and test file inside <code className="font-mono text-xs">/android</code>.
          </p>
        </div>
        <div className="relative w-full sm:w-72">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Filter by file name or path..."
            className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-900 text-slate-900 dark:text-slate-100 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-teal-600"
          />
        </div>
      </div>

      {/* Category tabs */}
      <div className="flex flex-wrap gap-1.5 pb-1">
        {categories.map((cat) => (
          <button
            key={cat}
            type="button"
            onClick={() => setCategoryFilter(cat)}
            className={`px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 ${
              categoryFilter === cat
                ? 'bg-slate-900 text-white dark:bg-slate-100 dark:text-slate-900'
                : 'text-slate-600 dark:text-slate-400 bg-slate-100 dark:bg-slate-800/80 hover:bg-slate-200 dark:hover:bg-slate-800'
            }`}
          >
            {cat}
          </button>
        ))}
      </div>

      {/* Split file browser */}
      <div className="grid gap-4 lg:grid-cols-12 items-start">
        <aside className="lg:col-span-4 border border-slate-200 dark:border-slate-800 rounded-xl bg-white dark:bg-slate-900 overflow-hidden">
          <div className="px-4 py-2.5 border-b border-slate-200 dark:border-slate-800 text-xs text-slate-500 dark:text-slate-400 flex justify-between">
            <span>Project Files</span>
            <span className="font-mono tabular-nums">{filteredFiles.length}</span>
          </div>
          <div className="max-h-[560px] overflow-y-auto divide-y divide-slate-100 dark:divide-slate-800/70">
            {filteredFiles.length === 0 ? (
              <p className="p-4 text-sm text-slate-500 dark:text-slate-400">No files match your filter.</p>
            ) : (
              filteredFiles.map((file) => {
                const active = file.path === selectedPath;
                return (
                  <button
                    key={file.path}
                    type="button"
                    onClick={() => setSelectedPath(file.path)}
                    className={`w-full text-left px-4 py-2.5 transition-colors flex items-start gap-2.5 ${
                      active
                        ? 'bg-teal-50 dark:bg-teal-950/50 text-teal-900 dark:text-teal-200'
                        : 'hover:bg-slate-50 dark:hover:bg-slate-800/40 text-slate-800 dark:text-slate-200'
                    }`}
                  >
                    <FileText className="w-3.5 h-3.5 mt-1 shrink-0 text-slate-400" />
                    <div className="min-w-0 flex-1">
                      <p className="text-xs font-medium truncate">{file.name}</p>
                      <p className="text-[11px] font-mono text-slate-500 dark:text-slate-400 truncate">
                        {file.category} · {file.lines} lines
                      </p>
                    </div>
                  </button>
                );
              })
            )}
          </div>
        </aside>

        <div className="lg:col-span-8 border border-slate-200 dark:border-slate-800 rounded-xl bg-white dark:bg-slate-900 overflow-hidden">
          <div className="px-4 py-2.5 border-b border-slate-200 dark:border-slate-800 flex flex-wrap items-center justify-between gap-2">
            <p className="font-mono text-xs text-slate-700 dark:text-slate-300 truncate">{selectedPath}</p>
            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={handleCopy}
                disabled={!content || loading}
                className="inline-flex items-center gap-1.5 px-2.5 py-1 text-xs font-medium rounded-md border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-800 transition-colors"
              >
                {copied ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
                {copied ? 'Copied' : 'Copy'}
              </button>
              <button
                type="button"
                onClick={handleDownloadSingle}
                disabled={!content || loading}
                className="inline-flex items-center gap-1.5 px-2.5 py-1 text-xs font-medium rounded-md border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-800 transition-colors"
              >
                <Download className="w-3.5 h-3.5" />
                Save File
              </button>
            </div>
          </div>

          <div className="max-h-[560px] overflow-auto bg-slate-50 dark:bg-slate-950 font-mono text-xs leading-relaxed">
            {loading ? (
              <div className="p-6 text-slate-500 dark:text-slate-400">Loading source file...</div>
            ) : error ? (
              <div className="p-6 text-rose-600 dark:text-rose-400">{error}</div>
            ) : (
              <table className="w-full border-collapse">
                <tbody>
                  {lines.map((line, i) => (
                    <tr key={i} className="hover:bg-slate-100/70 dark:hover:bg-slate-900/60">
                      <td className="select-none text-right pr-3 pl-3 py-0 text-slate-400 dark:text-slate-600 tabular-nums align-top w-12">
                        {i + 1}
                      </td>
                      <td className="pr-4 py-0 text-slate-800 dark:text-slate-200 whitespace-pre">
                        {line || ' '}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
