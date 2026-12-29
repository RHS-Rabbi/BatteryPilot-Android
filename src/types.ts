export interface ProjectFileEntry {
  path: string;
  name: string;
  size: number;
  lines: number;
  category: string;
  ext: string;
}

export interface ProjectTreeResponse {
  fileCount: number;
  kotlinFiles: number;
  xmlFiles: number;
  totalLines: number;
  totalBytes: number;
  files: ProjectFileEntry[];
}

export interface StringPair {
  key: string;
  en: string;
  bn: string;
}

export type HubSection = 'overview' | 'source' | 'lab' | 'localization' | 'build';
