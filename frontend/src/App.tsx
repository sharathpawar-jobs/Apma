import { Suspense, lazy } from 'react';
import { Routes, Route } from 'react-router-dom';
import { Loader2 } from 'lucide-react';
import Layout from './components/Layout';
import Login from './pages/Login';
import Signup from './pages/Signup';
import ForgotPassword from './pages/ForgotPassword';
import ForgotUsername from './pages/ForgotUsername';
import ProtectedRoute from './components/ProtectedRoute';
import Dashboard from './pages/Dashboard';
import NewProject from './pages/NewProject';
import RepositoryAnalysis from './pages/RepositoryAnalysis';
import AIAssessment from './pages/AIAssessment';

// Split out of the main bundle: these pull in heavy libraries (jsPDF,
// html2canvas, JSZip) that most sessions never touch, so nobody should pay
// for downloading them unless they actually open Infrastructure or Reports.
const Infrastructure = lazy(() => import('./pages/Infrastructure'));
const TargetArchitecture = lazy(() => import('./pages/TargetArchitecture'));
const Reports = lazy(() => import('./pages/Reports'));
const CostEstimation = lazy(() => import('./pages/CostEstimation'));
const Health = lazy(() => import('./pages/Health'));
const MigrationGuide = lazy(() => import('./pages/MigrationGuide'));

function PageFallback() {
  return (
    <div className="flex items-center justify-center h-64">
      <Loader2 size={32} className="animate-spin text-aws-blue" />
    </div>
  );
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/signup" element={<Signup />} />
      <Route path="/forgot-password" element={<ForgotPassword />} />
      <Route path="/forgot-username" element={<ForgotUsername />} />
      <Route
        path="/*"
        element={
          <ProtectedRoute>
            <Layout>
              <Suspense fallback={<PageFallback />}>
                <Routes>
                  <Route path="/" element={<Dashboard />} />
                  <Route path="/projects/new" element={<NewProject />} />
                  <Route path="/projects/:id/analysis" element={<RepositoryAnalysis />} />
                  <Route path="/projects/:id/assessment" element={<AIAssessment />} />
                  <Route path="/projects/:id/infrastructure" element={<Infrastructure />} />
                  <Route path="/projects/:id/architecture" element={<TargetArchitecture />} />
                  <Route path="/projects/:id/reports" element={<Reports />} />
                  <Route path="/projects/:id/cost-estimation" element={<CostEstimation />} />
                  <Route path="/projects/:id/migration-guide" element={<MigrationGuide />} />
                  <Route path="/health" element={<Health />} />
                </Routes>
              </Suspense>
            </Layout>
          </ProtectedRoute>
        }
      />
    </Routes>
  );
}
