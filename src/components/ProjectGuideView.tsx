import React from 'react';
import { Download, FolderTree, Terminal } from 'lucide-react';

const RTM_ROWS = [
  ['FR1', 'Medicine Catalogue & Box/Strip/Tablet Pack Hierarchy', 'shared-domain/.../pack/*, CentralMedicineEntity', 'Supported'],
  ['FR2', 'Batch Inventory, FEFO & 90-Day Expiry Report', 'FefoBatchPickingStrategy, BatchStateFactory', 'Supported'],
  ['FR3', 'Offline Branch POS, Barcode, Receipt, Returns, Counting', 'PosCheckoutService, ReturnService, Mock Adapters', 'Supported'],
  ['FR4', 'Operation-Based Resumable Sync & Transactional Outbox', 'OutboxSyncService, CentralSyncService, SyncAcknowledgementEntity', 'Supported'],
  ['FR5', 'Deterministic Conflict Resolution (Old Price, Negative Stock, Recall)', 'OldPriceSaleConflictStrategy, NegativeStockConflictStrategy, OfflineRecallConflictStrategy', 'Supported'],
  ['FR6', 'Branch-to-Branch Transfers (DISPATCHED → IN_TRANSIT → RECEIVED)', 'BranchTransferService, CentralTransferEntity', 'Supported'],
  ['FR7', 'Central Batch Recall & Consolidated Reporting', 'RecallManagementService, LocalInventoryObserver', 'Supported'],
  ['FR8', 'Prescription-Only Sales Validation & Register', 'PrescriptionValidator, PrescriptionEntity', 'Supported'],
  ['FR9', 'Automatic Reordering Formula', 'ReorderCalculator, CentralAnalyticsService', 'Supported'],
  ['FR10', 'Head Office Central Dashboard & Filters', 'HeadOfficeWebController, dashboard.html', 'Supported'],
  ['QA1', '72h Offline Continuity & 5,000 Sales Simulation', 'QaPerformanceAndOfflineSimulationTest', 'Run mvn test locally'],
  ['QA2', '3-Branch Chaos Convergence & Reconciliation Equation', 'Qa2ChaosConvergenceTest, InventoryReconciliationFormula', 'Run mvn test locally'],
  ['QA3', '5-Item Checkout < 300ms p95 & Barcode < 50ms', 'QaPerformanceAndOfflineSimulationTest', 'Run mvn test locally'],
  ['QA4', 'Medicine Safety (0 Expired, 0 Recalled, 0 Unprescribed Rx)', 'FefoAndSafetyUnitTest, BranchPosIntegrationTest', 'Run mvn test locally'],
  ['QA5', '800-Sale Low-Bandwidth Resumable Sync Simulation', 'Qa5LowBandwidthResumeTest', 'Run mvn test locally'],
];

export const ProjectGuideView: React.FC = () => {
  return (
    <div className="space-y-6">
      {/* Honest Environment Disclosure + Download CTA */}
      <section className="bg-white border border-slate-200 rounded-lg p-6">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="max-w-3xl space-y-2">
            <h2 className="text-lg font-bold text-slate-900">
              PharmaSync Java 21 + Spring Boot 3 Maven Multi-Module Project
            </h2>
            <p className="text-sm text-slate-600">
              The complete Java 21 / Spring Boot 3.3.5 Maven source code (<span className="font-mono-num">shared-domain</span>,{' '}
              <span className="font-mono-num">branch-app</span>, <span className="font-mono-num">head-office-app</span>, Thymeleaf UI,
              PostgreSQL schema, ArchUnit &amp; QA tests, and Windows <span className="font-mono-num">.bat</span> scripts) has been generated under{' '}
              <span className="font-mono-num">/PharmaSync/</span> and packaged into <span className="font-mono-num">PharmaSync.zip</span>.
            </p>
            <p className="text-xs text-amber-800 bg-amber-50 border border-amber-200 rounded-md px-3 py-2">
              Environment Limitation Note: JDK 21, Maven, and PostgreSQL are not installed inside this browser-hosting Linux container, so{' '}
              <span className="font-mono-num">mvn clean test</span> and Spring Boot servers must be executed on your Windows 10/11 PC after extracting{' '}
              <span className="font-mono-num">PharmaSync.zip</span>. The interactive Branch POS and Head Office tabs here mirror those exact domain rules in the browser.
            </p>
          </div>
          <a
            href="/PharmaSync.zip"
            download="PharmaSync.zip"
            className="inline-flex items-center gap-2 px-5 py-2.5 text-sm font-semibold rounded-md bg-emerald-700 text-white hover:bg-emerald-800 transition-colors whitespace-nowrap shrink-0"
          >
            <Download className="w-4 h-4" />
            Download PharmaSync.zip
          </a>
        </div>
      </section>

      {/* Simple Bangla Setup & Architecture Guide */}
      <section className="bg-white border border-slate-200 rounded-lg p-6 space-y-5">
        <h3 className="text-base font-bold text-slate-900">
          সহজ বাংলা গাইড: প্রজেক্ট বোঝা ও Windows-এ চালানোর নিয়ম
        </h3>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6 text-sm text-slate-700 pt-1">
          <div className="space-y-1">
            <div className="font-semibold text-emerald-800">১. shared-domain মডিউল</div>
            <p className="text-xs leading-relaxed text-slate-600">
              এখানে ওষুধের প্যাক হিসাব (Box → Strip → Tablet), প্রেসক্রিপশন ভ্যালিডেশন, রি-অর্ডার সূত্র এবং সিঙ্ক অপারেশনের কমন ক্লাসগুলো রাখা হয়েছে।
            </p>
          </div>
          <div className="space-y-1">
            <div className="font-semibold text-emerald-800">২. branch-app (Port 8081)</div>
            <p className="text-xs leading-relaxed text-slate-600">
              প্রতিটি শাখার স্বাধীন অফলাইন POS অ্যাপ। এতে লোকাল H2 ফাইল ডাটাবেজ ও Transactional Outbox আছে। ইন্টারনেট ছাড়াই বিক্রি ও রিসিট তৈরি হয়।
            </p>
          </div>
          <div className="space-y-1">
            <div className="font-semibold text-emerald-800">৩. head-office-app (Port 8080)</div>
            <p className="text-xs leading-relaxed text-slate-600">
              কেন্দ্রীয় PostgreSQL ডাটাবেজ সার্ভার। UUID দিয়ে ডুপ্লিকেট আটকায়, কনফ্লিক্ট (পুরনো দাম, নেগেটিভ স্টক, অফলাইন রিকল) সমাধান করে ও ড্যাশবোর্ড দেখায়।
            </p>
          </div>
        </div>

        <div className="border-t border-slate-200 pt-4 space-y-2">
          <div className="flex items-center gap-2 text-xs font-semibold text-slate-800">
            <Terminal className="w-4 h-4 text-emerald-700" />
            Windows 10/11 Command Prompt / VS Code Terminal Commands:
          </div>
          <pre className="bg-slate-50 rounded-md p-4 text-xs font-mono-num text-slate-800 overflow-x-auto leading-relaxed">
{`1. PostgreSQL ডাটাবেজ তৈরি করুন:
   psql -U postgres -f scripts\\setup-postgres.sql

2. সব ইউনিট, ইন্টিগ্রেশন, ArchUnit এবং QA টেস্ট চালান:
   scripts\\run-all-tests.bat

3. প্রথম টার্মিনালে Head Office (Port 8080, admin / admin123) চালান:
   scripts\\start-head-office.bat

4. দ্বিতীয় টার্মিনালে Branch 1 (Port 8081, pharmacist / pharma123) চালান:
   scripts\\start-branch-1.bat`}
          </pre>
        </div>
      </section>

      {/* Maven Structure + RTM */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-4 bg-white border border-slate-200 rounded-lg p-5">
          <div className="flex items-center gap-2 mb-3">
            <FolderTree className="w-4 h-4 text-emerald-700" />
            <h3 className="text-sm font-semibold text-slate-900">Maven Multi-Module Layout</h3>
          </div>
          <pre className="text-xs font-mono-num text-slate-700 leading-relaxed overflow-x-auto">
{`PharmaSync/
├── pom.xml
├── README.md
├── shared-domain/
│   ├── enums/ (BatchStatus, OperationType...)
│   ├── pack/ (BoxPack, StripPack, TabletUnit)
│   ├── command/ (OperationEnvelope)
│   ├── dto/ (SaleRequestDto, SyncBatchRequest...)
│   └── rules/ (Prescription, Reorder, Reconciliation)
├── branch-app/ (Port 8081, H2 File DB)
│   ├── entity/ & repository/
│   ├── pattern/ (State, Strategy, Adapter, Observer)
│   ├── service/ (PosCheckout, OutboxSync...)
│   ├── security/ & controller/
│   └── resources/templates/ (13 Thymeleaf views)
├── head-office-app/ (Port 8080, PostgreSQL)
│   ├── entity/ & repository/
│   ├── conflict/ (3 Deterministic Strategies)
│   ├── service/ (CentralSync, Recall, Analytics)
│   ├── security/ & controller/
│   └── resources/templates/ (12 Thymeleaf views)
├── documentation/ (Architecture, API, RTM, Bangla)
└── scripts/ (Windows .bat & setup-postgres.sql)`}
          </pre>
        </div>

        <div className="lg:col-span-8 bg-white border border-slate-200 rounded-lg p-5">
          <h3 className="text-sm font-semibold text-slate-900 mb-3">
            Requirements Traceability Matrix (FR1–FR10 &amp; QA1–QA5)
          </h3>
          <div className="overflow-x-auto">
            <table className="w-full text-xs">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500 uppercase">
                  <th className="py-2 text-left">ID</th>
                  <th className="py-2 text-left">Requirement</th>
                  <th className="py-2 text-left">Primary Classes</th>
                  <th className="py-2 text-left">Status</th>
                </tr>
              </thead>
              <tbody>
                {RTM_ROWS.map(([id, desc, cls, status]) => (
                  <tr key={id} className="border-b border-slate-100">
                    <td className="py-1.5 font-mono-num font-semibold text-emerald-800">{id}</td>
                    <td className="py-1.5 text-slate-800">{desc}</td>
                    <td className="py-1.5 font-mono-num text-slate-600">{cls}</td>
                    <td className="py-1.5 font-semibold text-slate-700 whitespace-nowrap">{status}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
};
