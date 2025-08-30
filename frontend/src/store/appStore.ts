import { create } from 'zustand';

interface Repository {
  id: number;
  name: string;
  gitUrl: string;
  defaultBranch: string;
  status: string;
  createdAt: string;
  lastAnalyzedAt?: string;
}

interface PullRequest {
  id: number;
  prNumber: number;
  title: string;
  description?: string;
  sourceBranch: string;
  targetBranch: string;
  authorUsername: string;
  status: string;
  createdAt: string;
  updatedAt: string;
  repository: Repository;
}

// Removed unused CodeAnalysisResult interface

interface DashboardStats {
  activeRepositories: number;
  analyzingRepositories: number;
  recentAnalyses: number;
  lastUpdated: string;
}

interface AppState {
  sidebarOpen: boolean;
  repositories: Repository[];
  pullRequests: PullRequest[];
  dashboardStats: DashboardStats | null;
  selectedRepository: Repository | null;
  loading: boolean;
  error: string | null;
  
  // Actions
  toggleSidebar: () => void;
  setRepositories: (repos: Repository[]) => void;
  setPullRequests: (prs: PullRequest[]) => void;
  setDashboardStats: (stats: DashboardStats) => void;
  setSelectedRepository: (repo: Repository | null) => void;
  setLoading: (loading: boolean) => void;
  setError: (error: string | null) => void;
  clearError: () => void;
}

export const useAppStore = create<AppState>((set) => ({
  sidebarOpen: true,
  repositories: [],
  pullRequests: [],
  dashboardStats: null,
  selectedRepository: null,
  loading: false,
  error: null,
  
  toggleSidebar: () => set((state) => ({ sidebarOpen: !state.sidebarOpen })),
  
  setRepositories: (repos) => set({ repositories: repos }),
  
  setPullRequests: (prs) => set({ pullRequests: prs }),
  
  setDashboardStats: (stats) => set({ dashboardStats: stats }),
  
  setSelectedRepository: (repo) => set({ selectedRepository: repo }),
  
  setLoading: (loading) => set({ loading }),
  
  setError: (error) => set({ error }),
  
  clearError: () => set({ error: null }),
}));