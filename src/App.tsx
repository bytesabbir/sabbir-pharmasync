/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import { useState } from 'react';
import { Download } from 'lucide-react';
import { createInitialWorld, PharmaSyncWorld } from './domain/pharmasyncEngine';
import { BranchSimulatorView } from './components/BranchSimulatorView';
import { HeadOfficeView } from './components/HeadOfficeView';
import { ProjectGuideView } from './components/ProjectGuideView';

type ActiveWorkspace = 'branch' | 'headoffice' | 'guide';

const TODAY_ISO = '2026-11-26';

export default function App() {
  const [workspace, setWorkspace] = useState<ActiveWorkspace>('branch');
  const [selectedBranchId, setSelectedBranchId] = useState<string>('BR-01');
  const [world, setWorld] = useState<PharmaSyncWorld>(() => createInitialWorld(TODAY_ISO));

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900 flex flex-col">
      {/* Strict 3-zone Top Bar Contract */}
      <header className="bg-white border-b border-slate-200 px-6 py-3.5 flex items-center justify-between gap-8">
        <a
          href="#top"
          onClick={(e) => {
            e.preventDefault();
            setWorkspace('branch');
          }}
          className="text-lg font-bold tracking-tight text-emerald-800 whitespace-nowrap shrink-0"
        >
          PharmaSync
        </a>

        <nav className="flex items-center gap-6 text-sm font-medium" aria-label="Primary workspaces">
          <button
            type="button"
            onClick={() => setWorkspace('branch')}
            className={`whitespace-nowrap shrink-0 pb-0.5 transition-colors ${
              workspace === 'branch'
                ? 'text-emerald-800 font-semibold border-b-2 border-emerald-700'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Branch POS
          </button>
          <button
            type="button"
            onClick={() => setWorkspace('headoffice')}
            className={`whitespace-nowrap shrink-0 pb-0.5 transition-colors ${
              workspace === 'headoffice'
                ? 'text-emerald-800 font-semibold border-b-2 border-emerald-700'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Head Office
          </button>
          <button
            type="button"
            onClick={() => setWorkspace('guide')}
            className={`whitespace-nowrap shrink-0 pb-0.5 transition-colors ${
              workspace === 'guide'
                ? 'text-emerald-800 font-semibold border-b-2 border-emerald-700'
                : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Project &amp; Bangla Guide
          </button>
        </nav>

        <div className="shrink-0">
          <a
            href="/PharmaSync.zip"
            download="PharmaSync.zip"
            className="inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold text-white bg-emerald-700 rounded-md hover:bg-emerald-800 transition-colors whitespace-nowrap shrink-0"
          >
            <Download className="w-3.5 h-3.5" />
            Download ZIP
          </a>
        </div>
      </header>

      <main className="flex-1 max-w-7xl w-full mx-auto px-6 py-6">
        {workspace === 'branch' && (
          <BranchSimulatorView
            world={world}
            onUpdateWorld={setWorld}
            selectedBranchId={selectedBranchId}
            onSelectBranch={setSelectedBranchId}
            todayIso={TODAY_ISO}
          />
        )}
        {workspace === 'headoffice' && (
          <HeadOfficeView world={world} onUpdateWorld={setWorld} todayIso={TODAY_ISO} />
        )}
        {workspace === 'guide' && <ProjectGuideView />}
      </main>
    </div>
  );
}
