import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { reportApi } from '../services/api';
import { FileText, Download, Loader2 } from 'lucide-react';
import jsPDF from 'jspdf';
import autoTable from 'jspdf-autotable';

interface Recommendation {
  id?: string;
  title: string;
  description: string;
  category: string;
  priority: string;
  effortEstimate: string;
  awsServices: string;
  isAutomated: boolean;
}

export default function Reports() {
  const { id } = useParams<{ id: string }>();
  const [isExporting, setIsExporting] = useState(false);

  const { data, isLoading } = useQuery({
    queryKey: ['report', id],
    queryFn: () => reportApi.getSummary(id!),
    enabled: !!id && id !== 'latest',
  });

  const { data: costResp } = useQuery({
    queryKey: ['cost-estimation', id, 'report'],
    queryFn: () => reportApi.getCostEstimation(id!, 'prod'),
    enabled: !!id && id !== 'latest',
    retry: false,
  });

  const report = data?.data;
  const cost = costResp?.data;

  const handleExportPDF = () => {
    if (!report) return;
    setIsExporting(true);
    try {
      const doc = new jsPDF();
      const pageWidth = doc.internal.pageSize.getWidth();
      const margin = 14;
      let y = 20;

      const heading = (text: string) => {
        doc.setFontSize(13);
        doc.setFont('helvetica', 'bold');
        doc.setTextColor(30, 41, 59);
        doc.text(text, margin, y);
        y += 7;
        doc.setDrawColor(226, 232, 240);
        doc.line(margin, y - 3, pageWidth - margin, y - 3);
        doc.setFont('helvetica', 'normal');
        doc.setTextColor(0, 0, 0);
      };

      const field = (label: string, value: string) => {
        doc.setFontSize(9);
        doc.setTextColor(100, 116, 139);
        doc.text(label, margin, y);
        doc.setTextColor(0, 0, 0);
        doc.setFontSize(10);
        const lines = doc.splitTextToSize(value || 'N/A', pageWidth - margin * 2);
        doc.text(lines, margin, y + 5);
        y += 5 + lines.length * 5 + 3;
      };

      const ensureSpace = (needed: number) => {
        if (y + needed > doc.internal.pageSize.getHeight() - 15) {
          doc.addPage();
          y = 20;
        }
      };

      // Title
      doc.setFontSize(18);
      doc.setFont('helvetica', 'bold');
      doc.text('Modernization Assessment Report', margin, y);
      y += 7;
      doc.setFontSize(10);
      doc.setFont('helvetica', 'normal');
      doc.setTextColor(100, 116, 139);
      doc.text(`Generated ${new Date().toLocaleString()}`, margin, y);
      doc.setTextColor(0, 0, 0);
      y += 12;

      // Project Summary
      if (report.project) {
        ensureSpace(40);
        heading('Project Summary');
        field('Name', report.project.name);
        field('Status', report.project.status);
        field('Repository', report.project.repositoryUrl);
        field('Created', report.project.createdAt ? new Date(report.project.createdAt).toLocaleDateString() : 'N/A');
      }

      // Repository Analysis
      if (report.analysis) {
        const a = report.analysis;
        ensureSpace(60);
        heading('Repository Analysis');
        field('Total Files', String(a.totalFiles ?? 'N/A'));
        field('Lines of Code', String(a.totalLinesOfCode ?? 'N/A'));
        field('Primary Language', a.primaryLanguage || 'N/A');
        field('Complexity Score', a.complexityScore != null ? `${a.complexityScore.toFixed(1)}/10` : 'N/A');
        field('Database', a.databaseType || 'N/A');
        field('Has Tests', a.hasTests ? 'Yes' : 'No');

        if (a.languageBreakdown && Object.keys(a.languageBreakdown).length > 0) {
          ensureSpace(30);
          autoTable(doc, {
            startY: y,
            margin: { left: margin, right: margin },
            head: [['Language', 'Lines', '% of Codebase']],
            body: Object.entries(a.languageBreakdown as Record<string, number>)
              .sort(([, x], [, yv]) => yv - x)
              .map(([lang, lines]) => [
                lang,
                lines.toLocaleString(),
                `${((lines / a.totalLinesOfCode) * 100).toFixed(1)}%`,
              ]),
            styles: { fontSize: 9 },
            headStyles: { fillColor: [30, 64, 175] },
          });
          y = (doc as any).lastAutoTable.finalY + 10;
        }

        if (a.dependencies && Object.keys(a.dependencies).length > 0) {
          ensureSpace(30);
          autoTable(doc, {
            startY: y,
            margin: { left: margin, right: margin },
            head: [['Dependency', 'Value']],
            body: Object.entries(a.dependencies as Record<string, string>).map(([k, v]) => [k.replace(/_/g, ' '), v]),
            styles: { fontSize: 9 },
            headStyles: { fillColor: [30, 64, 175] },
          });
          y = (doc as any).lastAutoTable.finalY + 10;
        }
      }

      // AI Assessment
      if (report.assessment) {
        const asmt = report.assessment;
        ensureSpace(50);
        heading('AI Assessment');
        field('Modernization Strategy', asmt.modernizationStrategy || 'N/A');
        field('Readiness Score', asmt.readinessScore != null ? `${asmt.readinessScore}%` : 'N/A');
        field('Risk Level', asmt.riskLevel || 'N/A');
        field('Estimated Effort', asmt.estimatedEffortWeeks != null ? `${asmt.estimatedEffortWeeks} weeks` : 'N/A');
        field('Summary', asmt.summary || 'N/A');

        if (asmt.targetArchitecture && Object.keys(asmt.targetArchitecture).length > 0) {
          ensureSpace(30);
          autoTable(doc, {
            startY: y,
            margin: { left: margin, right: margin },
            head: [['Component', 'Target AWS Service']],
            body: Object.entries(asmt.targetArchitecture as Record<string, string>).map(([k, v]) => [k, v]),
            styles: { fontSize: 9 },
            headStyles: { fillColor: [21, 128, 61] },
          });
          y = (doc as any).lastAutoTable.finalY + 10;
        }

        if (asmt.migrationPhases && asmt.migrationPhases.length > 0) {
          ensureSpace(30);
          autoTable(doc, {
            startY: y,
            margin: { left: margin, right: margin },
            head: [['Phase', 'Name', 'Duration', 'Description']],
            body: asmt.migrationPhases.map((p: any) => [p.phase, p.name, p.duration, p.description]),
            styles: { fontSize: 8 },
            headStyles: { fillColor: [21, 128, 61] },
          });
          y = (doc as any).lastAutoTable.finalY + 10;
        }

        if (asmt.recommendations && asmt.recommendations.length > 0) {
          ensureSpace(20);
          doc.setFontSize(11);
          doc.setFont('helvetica', 'bold');
          doc.text('Recommendations', margin, y);
          y += 5;
          doc.setFont('helvetica', 'normal');
          autoTable(doc, {
            startY: y,
            margin: { left: margin, right: margin },
            head: [['Title', 'Category', 'Priority', 'Effort', 'AWS Services']],
            body: asmt.recommendations.map((r: Recommendation) => [
              r.title, r.category, r.priority, r.effortEstimate, r.awsServices,
            ]),
            styles: { fontSize: 8 },
            headStyles: { fillColor: [124, 58, 237] },
            columnStyles: { 4: { cellWidth: 45 } },
          });
          y = (doc as any).lastAutoTable.finalY + 10;
        }

        if (asmt.scores && Object.keys(asmt.scores).length > 0) {
          ensureSpace(30);
          doc.setFontSize(11);
          doc.setFont('helvetica', 'bold');
          doc.text('Executive Dashboard', margin, y);
          y += 5;
          doc.setFont('helvetica', 'normal');
          autoTable(doc, {
            startY: y,
            margin: { left: margin, right: margin },
            head: [['Metric', 'Score']],
            body: Object.entries(asmt.scores as Record<string, number>).map(([k, v]) => [
              k.replace(/([A-Z])/g, ' $1').trim(), `${v}/100`,
            ]),
            styles: { fontSize: 9 },
            headStyles: { fillColor: [30, 64, 175] },
          });
          y = (doc as any).lastAutoTable.finalY + 10;
        }

        const findings = asmt.detailedFindings;
        if (findings?.technicalRisks) {
          const riskRows: string[][] = [];
          (['high', 'medium', 'low'] as const).forEach((tier) => {
            (findings.technicalRisks[tier] || []).forEach((item: string) => {
              riskRows.push([tier.toUpperCase(), item]);
            });
          });
          if (riskRows.length > 0) {
            ensureSpace(30);
            doc.setFontSize(11);
            doc.setFont('helvetica', 'bold');
            doc.text('Technical Risks', margin, y);
            y += 5;
            doc.setFont('helvetica', 'normal');
            autoTable(doc, {
              startY: y,
              margin: { left: margin, right: margin },
              head: [['Severity', 'Risk']],
              body: riskRows,
              styles: { fontSize: 9 },
              headStyles: { fillColor: [185, 28, 28] },
            });
            y = (doc as any).lastAutoTable.finalY + 10;
          }
        }

        if (findings?.roadmap && findings.roadmap.length > 0) {
          ensureSpace(30);
          doc.setFontSize(11);
          doc.setFont('helvetica', 'bold');
          doc.text('Modernization Roadmap', margin, y);
          y += 5;
          doc.setFont('helvetica', 'normal');
          autoTable(doc, {
            startY: y,
            margin: { left: margin, right: margin },
            head: [['Phase', 'Name', 'Focus']],
            body: findings.roadmap.map((p: any) => [p.phase, p.name, p.focus]),
            styles: { fontSize: 8 },
            headStyles: { fillColor: [55, 65, 81] },
          });
          y = (doc as any).lastAutoTable.finalY + 10;
        }
      }

      // Cost Estimation
      if (cost) {
        ensureSpace(40);
        heading('Cost Estimation (Production)');
        field('Current Monthly Cost', `$${cost.currentEstimatedCost?.total?.toLocaleString() ?? 'N/A'}`);
        field('Projected Monthly Cost (AWS)', `$${cost.projectedMonthlyCost?.total?.toLocaleString() ?? 'N/A'}`);
        field('Monthly Savings', `$${cost.savings?.monthly?.toLocaleString() ?? 'N/A'} (${cost.savings?.percent ?? 'N/A'}%)`);
        field('Annual Savings', `$${cost.savings?.annual?.toLocaleString() ?? 'N/A'}`);
        field('Break Even', cost.savings?.breakEvenMonths != null ? `${cost.savings.breakEvenMonths} months` : 'N/A (projected cost is not lower than current)');
      }

      const safeName = (report.project?.name || 'project').toLowerCase().replace(/[^a-z0-9]+/g, '-');
      doc.save(`modernization-report-${safeName}.pdf`);
    } finally {
      setIsExporting(false);
    }
  };

  if (isLoading) {
    return (
      <div className="flex items-center justify-center h-64">
        <Loader2 size={32} className="animate-spin text-aws-blue" />
      </div>
    );
  }

  return (
    <div>
      <div className="flex justify-between items-center mb-6">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Reports</h1>
          <p className="text-sm text-gray-600 mt-1">Generated modernization reports</p>
        </div>
        <button
          onClick={handleExportPDF}
          disabled={!report || isExporting}
          className="btn-secondary flex items-center gap-2 disabled:opacity-50"
        >
          {isExporting ? <Loader2 size={16} className="animate-spin" /> : <Download size={16} />}
          {isExporting ? 'Exporting...' : 'Export PDF'}
        </button>
      </div>

      {!report ? (
        <div className="card p-12 text-center">
          <FileText size={48} className="mx-auto text-gray-300 mb-4" />
          <h3 className="text-lg font-medium text-gray-900 mb-2">No Reports Available</h3>
          <p className="text-gray-500">Select a project to view its modernization report.</p>
        </div>
      ) : (
        <div className="space-y-6">
          {/* Project Summary */}
          {report.project && (
            <div className="card p-6">
              <h2 className="text-lg font-semibold mb-4">Project Summary</h2>
              <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                <div>
                  <p className="text-sm text-gray-500">Name</p>
                  <p className="font-medium">{report.project.name}</p>
                </div>
                <div>
                  <p className="text-sm text-gray-500">Status</p>
                  <p className="font-medium">{report.project.status}</p>
                </div>
                <div>
                  <p className="text-sm text-gray-500">Repository</p>
                  <p className="font-medium text-sm truncate">{report.project.repositoryUrl}</p>
                </div>
                <div>
                  <p className="text-sm text-gray-500">Created</p>
                  <p className="font-medium">{report.project.createdAt ? new Date(report.project.createdAt).toLocaleDateString() : 'N/A'}</p>
                </div>
              </div>
            </div>
          )}

          {/* Analysis Summary */}
          {report.analysis && (
            <div className="card p-6">
              <h2 className="text-lg font-semibold mb-4">Repository Analysis</h2>
              <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-6">
                <div className="p-3 bg-gray-50 rounded-lg">
                  <p className="text-sm text-gray-500">Files</p>
                  <p className="text-xl font-bold">{report.analysis.totalFiles?.toLocaleString()}</p>
                </div>
                <div className="p-3 bg-gray-50 rounded-lg">
                  <p className="text-sm text-gray-500">Lines of Code</p>
                  <p className="text-xl font-bold">{report.analysis.totalLinesOfCode?.toLocaleString()}</p>
                </div>
                <div className="p-3 bg-gray-50 rounded-lg">
                  <p className="text-sm text-gray-500">Primary Language</p>
                  <p className="text-xl font-bold">{report.analysis.primaryLanguage}</p>
                </div>
                <div className="p-3 bg-gray-50 rounded-lg">
                  <p className="text-sm text-gray-500">Complexity</p>
                  <p className="text-xl font-bold">{report.analysis.complexityScore?.toFixed(1)}/10</p>
                </div>
              </div>

              {report.analysis.languageBreakdown && Object.keys(report.analysis.languageBreakdown).length > 0 && (
                <div className="mb-4">
                  <h3 className="text-sm font-semibold text-gray-700 mb-2">Language Breakdown</h3>
                  <div className="space-y-1">
                    {Object.entries(report.analysis.languageBreakdown as Record<string, number>)
                      .sort(([, a], [, b]) => b - a)
                      .map(([lang, lines]) => (
                        <div key={lang} className="flex justify-between text-sm py-1 border-b border-gray-100 last:border-0">
                          <span className="text-gray-700">{lang}</span>
                          <span className="text-gray-500">
                            {lines.toLocaleString()} lines ({((lines / report.analysis.totalLinesOfCode) * 100).toFixed(1)}%)
                          </span>
                        </div>
                      ))}
                  </div>
                </div>
              )}

              {report.analysis.dependencies && Object.keys(report.analysis.dependencies).length > 0 && (
                <div>
                  <h3 className="text-sm font-semibold text-gray-700 mb-2">Dependencies Detected</h3>
                  <div className="grid grid-cols-2 md:grid-cols-3 gap-2">
                    {Object.entries(report.analysis.dependencies as Record<string, string>).map(([k, v]) => (
                      <div key={k} className="flex justify-between text-sm bg-gray-50 rounded px-2 py-1">
                        <span className="text-gray-500 capitalize">{k.replace(/_/g, ' ')}</span>
                        <span className="font-medium">{v}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}

          {/* Assessment Summary */}
          {report.assessment && (
            <div className="card p-6">
              <h2 className="text-lg font-semibold mb-4">AI Assessment</h2>
              <p className="text-gray-700 mb-4">{report.assessment.summary}</p>
              <div className="grid grid-cols-3 gap-4 mb-6">
                <div className="p-3 bg-blue-50 rounded-lg">
                  <p className="text-sm text-blue-600">Strategy</p>
                  <p className="font-bold text-blue-900">{report.assessment.modernizationStrategy}</p>
                </div>
                <div className="p-3 bg-green-50 rounded-lg">
                  <p className="text-sm text-green-600">Readiness</p>
                  <p className="font-bold text-green-900">{report.assessment.readinessScore}%</p>
                </div>
                <div className="p-3 bg-purple-50 rounded-lg">
                  <p className="text-sm text-purple-600">Timeline</p>
                  <p className="font-bold text-purple-900">{report.assessment.estimatedEffortWeeks} weeks</p>
                </div>
              </div>

              {report.assessment.targetArchitecture && Object.keys(report.assessment.targetArchitecture).length > 0 && (
                <div className="mb-6">
                  <h3 className="text-sm font-semibold text-gray-700 mb-2">Target Architecture</h3>
                  <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
                    {Object.entries(report.assessment.targetArchitecture as Record<string, string>).map(([k, v]) => (
                      <div key={k} className="p-2 bg-blue-50 rounded-lg border border-blue-100">
                        <p className="text-xs font-medium text-blue-600 uppercase">{k}</p>
                        <p className="text-sm font-semibold text-gray-900">{v}</p>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {report.assessment.recommendations && report.assessment.recommendations.length > 0 && (
                <div>
                  <h3 className="text-sm font-semibold text-gray-700 mb-2">
                    Recommendations ({report.assessment.recommendations.length})
                  </h3>
                  <div className="space-y-2">
                    {report.assessment.recommendations.map((rec: Recommendation, idx: number) => (
                      <div key={rec.id || idx} className="p-3 border border-gray-200 rounded-lg">
                        <div className="flex items-center justify-between mb-1">
                          <span className="font-medium text-sm text-gray-900">{rec.title}</span>
                          <span className={`text-xs font-medium px-2 py-0.5 rounded ${
                            rec.priority === 'HIGH' || rec.priority === 'CRITICAL' ? 'bg-red-100 text-red-700' :
                            rec.priority === 'MEDIUM' ? 'bg-yellow-100 text-yellow-700' : 'bg-gray-100 text-gray-700'
                          }`}>
                            {rec.priority}
                          </span>
                        </div>
                        <p className="text-sm text-gray-600">{rec.description}</p>
                        <div className="flex gap-4 mt-1 text-xs text-gray-500">
                          <span>{rec.category}</span>
                          <span>Effort: {rec.effortEstimate}</span>
                          <span>{rec.awsServices}</span>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {report.assessment.migrationPhases && report.assessment.migrationPhases.length > 0 && (
                <div className="mt-6 pt-6 border-t border-gray-100">
                  <h3 className="text-sm font-semibold text-gray-700 mb-3">Migration Phases</h3>
                  <div className="space-y-2">
                    {report.assessment.migrationPhases.map((phase: any, idx: number) => (
                      <div key={idx} className="flex gap-3 text-sm">
                        <span className="flex-shrink-0 w-6 h-6 rounded-full bg-aws-blue text-white flex items-center justify-center text-xs font-bold">
                          {phase.phase}
                        </span>
                        <div>
                          <span className="font-medium text-gray-900">{phase.name}</span>
                          <span className="text-gray-500"> ({phase.duration}) - </span>
                          <span className="text-gray-600">{phase.description}</span>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {report.assessment.scores && (
                <div className="mt-6 pt-6 border-t border-gray-100">
                  <h3 className="text-sm font-semibold text-gray-700 mb-3">Executive Dashboard</h3>
                  <div className="grid grid-cols-3 md:grid-cols-5 gap-2">
                    {Object.entries(report.assessment.scores as Record<string, number>).map(([k, v]) => (
                      <div key={k} className="p-2 bg-gray-50 rounded-lg text-center">
                        <p className="text-lg font-bold text-gray-900">{v}</p>
                        <p className="text-xs text-gray-500 capitalize">{k.replace(/([A-Z])/g, ' $1').trim()}</p>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {report.assessment.detailedFindings?.technicalRisks && (
                <div className="mt-6 pt-6 border-t border-gray-100">
                  <h3 className="text-sm font-semibold text-gray-700 mb-3">Technical Risks</h3>
                  <div className="grid grid-cols-1 md:grid-cols-3 gap-3 text-sm">
                    {(['high', 'medium', 'low'] as const).map((tier) => {
                      const items = report.assessment.detailedFindings.technicalRisks[tier];
                      if (!items || items.length === 0) return null;
                      return (
                        <div key={tier}>
                          <p className="text-xs font-bold uppercase text-gray-500 mb-1">{tier} risk</p>
                          <ul className="list-disc list-inside text-gray-600 space-y-0.5">
                            {items.map((item: string, i: number) => <li key={i}>{item}</li>)}
                          </ul>
                        </div>
                      );
                    })}
                  </div>
                </div>
              )}
            </div>
          )}

          {/* Cost Estimation Summary */}
          {cost && (
            <div className="card p-6">
              <h2 className="text-lg font-semibold mb-4">Cost Estimation (Production)</h2>
              <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                <div className="p-3 bg-red-50 rounded-lg">
                  <p className="text-sm text-red-600">Current Monthly</p>
                  <p className="text-xl font-bold text-red-700">${cost.currentEstimatedCost?.total?.toLocaleString()}</p>
                </div>
                <div className="p-3 bg-green-50 rounded-lg">
                  <p className="text-sm text-green-600">Projected Monthly</p>
                  <p className="text-xl font-bold text-green-700">${cost.projectedMonthlyCost?.total?.toLocaleString()}</p>
                </div>
                <div className="p-3 bg-blue-50 rounded-lg">
                  <p className="text-sm text-blue-600">Annual Savings</p>
                  <p className="text-xl font-bold text-blue-700">${cost.savings?.annual?.toLocaleString()}</p>
                </div>
                <div className="p-3 bg-purple-50 rounded-lg">
                  <p className="text-sm text-purple-600">Break Even</p>
                  <p className="text-xl font-bold text-purple-700">
                    {cost.savings?.breakEvenMonths != null ? `${cost.savings.breakEvenMonths} mo` : 'N/A'}
                  </p>
                </div>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
