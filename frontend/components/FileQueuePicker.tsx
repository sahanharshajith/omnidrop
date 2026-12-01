"use client";

import { formatBytes } from "@/lib/utils";
import { File as FileIcon, Trash2, Upload, X } from "lucide-react";

interface FileQueuePickerProps {
  files: File[];
  onAddFiles: (incoming: File[]) => void;
  onRemoveFile: (index: number) => void;
  onClearAll: () => void;
  disabled?: boolean;
}

export function FileQueuePicker({
  files,
  onAddFiles,
  onRemoveFile,
  onClearAll,
  disabled = false,
}: FileQueuePickerProps) {
  const totalBytes = files.reduce((sum, f) => sum + f.size, 0);

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between">
        <label className="text-xs font-semibold text-slate-700">
          Select Files ({files.length} queued{files.length > 0 ? ` · ${formatBytes(totalBytes)}` : ""})
        </label>
        {files.length > 0 && (
          <button
            type="button"
            onClick={onClearAll}
            disabled={disabled}
            className="inline-flex items-center text-[11px] font-medium text-rose-600 hover:text-rose-700 disabled:opacity-50"
          >
            <Trash2 className="mr-1 h-3 w-3" />
            Clear all
          </button>
        )}
      </div>

      <div className="relative flex flex-col items-center justify-center rounded-xl border-2 border-dashed border-slate-300 p-6 hover:border-indigo-500 transition-colors bg-slate-50/50">
        <input
          aria-label="Select files to transfer"
          type="file"
          multiple
          disabled={disabled}
          onChange={(e) => {
            if (e.target.files && e.target.files.length > 0) {
              onAddFiles(Array.from(e.target.files));
              e.target.value = "";
            }
          }}
          className="absolute inset-0 opacity-0 cursor-pointer disabled:cursor-not-allowed"
        />
        <Upload className="h-8 w-8 text-slate-400 mb-2" />
        <span className="text-xs font-semibold text-slate-700">
          {files.length === 0
            ? "Click or drag one or more files here"
            : "Click or drag to add more files to the queue"}
        </span>
        <span className="text-[11px] text-slate-400 mt-1">
          Multiple files supported · Streams offline over local TCP
        </span>
      </div>

      {files.length > 0 && (
        <ul className="max-h-48 overflow-y-auto divide-y divide-slate-100 rounded-lg border border-slate-200 bg-white">
          {files.map((file, idx) => (
            <li
              key={`${file.name}-${file.size}-${idx}`}
              className="flex items-center justify-between px-3 py-2 text-xs"
            >
              <div className="flex items-center space-x-2 min-w-0">
                <FileIcon className="h-3.5 w-3.5 text-indigo-500 shrink-0" />
                <span className="truncate font-medium text-slate-800">{file.name}</span>
                <span className="text-[11px] text-slate-400 shrink-0">
                  ({formatBytes(file.size)})
                </span>
              </div>
              <button
                type="button"
                aria-label={`Remove ${file.name}`}
                onClick={() => onRemoveFile(idx)}
                disabled={disabled}
                className="ml-2 rounded p-1 text-slate-400 hover:bg-slate-100 hover:text-rose-600 disabled:opacity-50"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
