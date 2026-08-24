import axios from 'axios';
import { useAuthStore } from '../store/authStore';
import type { InfrastructureConfig } from '../types';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api/v1',
  headers: {
    'Content-Type': 'application/json',
  },
});

// Request interceptor - add auth token
api.interceptors.request.use(
  (config) => {
    const token = useAuthStore.getState().token;
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Response interceptor - handle 401
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      useAuthStore.getState().logout();
      window.location.href = '/login';
    }
    return Promise.reject(error);
  }
);

// Project APIs
export const projectApi = {
  getAll: () => api.get('/projects'),
  getById: (id: string) => api.get(`/projects/${id}`),
  create: (data: { name: string; repositoryUrl: string; branch?: string; description?: string; sourceTechnology?: string; targetPlatform?: string; repositoryToken?: string }) =>
    api.post('/projects', data),
  // Backend validates name/repositoryUrl as required on the shared update
  // endpoint, so callers that only want to change one field (e.g. Infrastructure.tsx
  // changing targetPlatform) must pass the project's current full values through.
  // repositoryToken: omit/blank to leave the stored credential unchanged.
  update: (id: string, data: { name: string; repositoryUrl: string; branch?: string; description?: string; sourceTechnology?: string; targetPlatform?: string; repositoryToken?: string }) =>
    api.put(`/projects/${id}`, data),
  delete: (id: string) => api.delete(`/projects/${id}`),
};

// Analysis APIs
export const analysisApi = {
  getLatest: (projectId: string) => api.get(`/projects/${projectId}/analysis/latest`),
  getAll: (projectId: string) => api.get(`/projects/${projectId}/analysis`),
  trigger: (projectId: string) => api.post(`/projects/${projectId}/analysis/trigger`),
};

// Assessment APIs
export const assessmentApi = {
  get: (projectId: string) => api.get(`/projects/${projectId}/assessment`),
  generate: (projectId: string) => api.post(`/projects/${projectId}/assessment/generate`),
};

// Infrastructure APIs
export const infrastructureApi = {
  generate: (projectId: string, environment: string) =>
    api.post(`/projects/${projectId}/infrastructure/generate?environment=${environment}`),
  preview: (projectId: string, environment: string) =>
    api.get(`/projects/${projectId}/infrastructure/preview?environment=${environment}`),
};

// The project's persisted Infrastructure Configuration - the single source
// of truth Target Architecture, Cost Estimation, Terraform, the Dashboard,
// and the Report all read from. GET always succeeds (returns platform
// defaults if nothing has been saved yet); PUT persists a full or partial
// update (the backend fills any omitted field from what's already on record).
export const infrastructureConfigApi = {
  get: (projectId: string) => api.get<InfrastructureConfig>(`/projects/${projectId}/infrastructure/config`),
  update: (projectId: string, config: InfrastructureConfig) =>
    api.put<InfrastructureConfig>(`/projects/${projectId}/infrastructure/config`, config),
};

// Report APIs - the ephemeral overrides below are for a genuine one-off
// "what if" query only; they're never persisted, and the new CostEstimation
// page no longer sends any of them - it just reads the persisted
// InfrastructureConfig's cost, sourced by the backend automatically.
export interface CostEstimationParams {
  region?: string;
  taskCount?: number;
  instanceType?: string;
  nodeCount?: number;
  monthlyInvocations?: number;
  lambdaMemoryMb?: number;
  dbMinCapacityAcu?: number;
  dbMaxCapacityAcu?: number;
  dbInstanceCount?: number;
  storageGb?: number;
  natGatewayCount?: number;
}

export const reportApi = {
  getSummary: (projectId: string) => api.get(`/projects/${projectId}/reports/summary`),
  getCostEstimation: (projectId: string, params: CostEstimationParams = {}) =>
    api.get(`/projects/${projectId}/reports/cost-estimation`, { params }),
  getMigrationGuide: (projectId: string) => api.get(`/projects/${projectId}/reports/migration-guide`),
};

export default api;
