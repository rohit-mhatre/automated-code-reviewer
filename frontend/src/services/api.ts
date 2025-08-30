import axios from 'axios';

const API_BASE_URL = process.env.REACT_APP_API_URL || 'http://localhost:8080/api';

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('authToken');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem('authToken');
      window.location.href = '/login';
    }
    return Promise.reject(error);
  }
);

export const repositoryApi = {
  getAll: (page = 0, size = 20, search?: string) => 
    api.get('/repositories', { params: { page, size, search } }),
  
  getById: (id: number) => 
    api.get(`/repositories/${id}`),
  
  create: (repository: any) => 
    api.post('/repositories', repository),
  
  update: (id: number, repository: any) => 
    api.put(`/repositories/${id}`, repository),
  
  delete: (id: number) => 
    api.delete(`/repositories/${id}`),
  
  clone: (id: number) => 
    api.post(`/repositories/${id}/clone`),
};

export const pullRequestApi = {
  getAll: (page = 0, size = 20, status?: string, repositoryId?: number) => 
    api.get('/pull-requests', { params: { page, size, status, repositoryId } }),
  
  getById: (id: number) => 
    api.get(`/pull-requests/${id}`),
  
  getWithReviewers: (id: number) => 
    api.get(`/pull-requests/${id}/reviewers`),
  
  triggerAnalysis: (id: number) => 
    api.post(`/pull-requests/${id}/analyze`),
  
  assignReviewers: (id: number) => 
    api.post(`/pull-requests/${id}/assign-reviewers`),
  
  manualAssignReviewer: (prId: number, userId: number, reason?: string) => 
    api.post(`/pull-requests/${prId}/reviewers/${userId}`, null, { params: { reason } }),
  
  completeReview: (assignmentId: number, status: string) => 
    api.put(`/pull-requests/assignments/${assignmentId}/complete`, null, { params: { status } }),
};

export const analyticsApi = {
  getDashboard: () => 
    api.get('/analytics/dashboard'),
  
  getRepositoryTrends: (id: number, days = 30) => 
    api.get(`/analytics/repositories/${id}/trends`, { params: { days } }),
  
  getRepositoryMetrics: (id: number, startDate?: string, endDate?: string) => 
    api.get(`/analytics/repositories/${id}/metrics`, { params: { startDate, endDate } }),
  
  getQualitySummary: (id: number) => 
    api.get(`/analytics/repositories/${id}/quality-summary`),
  
  getMetricTypes: (id: number) => 
    api.get(`/analytics/repositories/${id}/metric-types`),
  
  getMetricTrend: (id: number, metricType: string, startDate?: string, endDate?: string) => 
    api.get(`/analytics/repositories/${id}/metrics/${metricType}`, { params: { startDate, endDate } }),
};

export const webhookApi = {
  github: (payload: string, signature?: string) => 
    api.post('/webhooks/github', payload, { 
      headers: { 
        'Content-Type': 'application/json',
        ...(signature && { 'X-Hub-Signature-256': signature })
      } 
    }),
};

export default api;