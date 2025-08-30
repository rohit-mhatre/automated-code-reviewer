import React, { useEffect } from 'react';
import {
  Box,
  Grid,
  Card,
  CardContent,
  Typography,
  Chip,
  CircularProgress,
  Paper,
} from '@mui/material';
import {
  Folder as RepositoryIcon,
  Analytics as AnalyticsIcon,
  Speed as SpeedIcon,
  TrendingUp as TrendingIcon,
} from '@mui/icons-material';
import { useAppStore } from '../store/appStore';
import { analyticsApi } from '../services/api';


const Dashboard: React.FC = () => {
  const { dashboardStats, setDashboardStats, loading, setLoading, setError } = useAppStore();

  useEffect(() => {
    loadDashboardData();
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const loadDashboardData = async () => {
    try {
      setLoading(true);
      const response = await analyticsApi.getDashboard();
      setDashboardStats(response.data);
    } catch (error) {
      setError('Failed to load dashboard data');
    } finally {
      setLoading(false);
    }
  };

  const StatCard: React.FC<{
    title: string;
    value: number | string | React.ReactNode;
    icon: React.ReactNode;
    color: string;
  }> = ({ title, value, icon, color }) => (
    <Card sx={{ height: '100%', background: 'linear-gradient(135deg, #1a1d35 0%, #2a2d4a 100%)' }}>
      <CardContent>
        <Box sx={{ display: 'flex', alignItems: 'center', mb: 2 }}>
          <Box sx={{ p: 1, borderRadius: 2, bgcolor: `${color}.main`, mr: 2 }}>
            {icon}
          </Box>
          <Typography variant="h6" color="text.secondary">
            {title}
          </Typography>
        </Box>
        <Typography variant="h3" component="div" color="primary.main">
          {loading ? <CircularProgress size={24} /> : (typeof value === 'string' || typeof value === 'number') ? value : value}
        </Typography>
      </CardContent>
    </Card>
  );

  if (loading && !dashboardStats) {
    return (
      <Box sx={{ display: 'flex', justifyContent: 'center', mt: 4 }}>
        <CircularProgress />
      </Box>
    );
  }

  return (
    <Box>
      <Typography variant="h4" gutterBottom color="primary.main" sx={{ fontWeight: 'bold' }}>
        Code Review Dashboard
      </Typography>
      
      <Grid container spacing={3} sx={{ mb: 3 }}>
        <Grid item xs={12} sm={6} md={3}>
          <StatCard
            title="Active Repositories"
            value={dashboardStats?.activeRepositories || 0}
            icon={<RepositoryIcon />}
            color="primary"
          />
        </Grid>
        <Grid item xs={12} sm={6} md={3}>
          <StatCard
            title="Analyzing"
            value={dashboardStats?.analyzingRepositories || 0}
            icon={<AnalyticsIcon />}
            color="secondary"
          />
        </Grid>
        <Grid item xs={12} sm={6} md={3}>
          <StatCard
            title="Recent Analyses"
            value={dashboardStats?.recentAnalyses || 0}
            icon={<SpeedIcon />}
            color="success"
          />
        </Grid>
        <Grid item xs={12} sm={6} md={3}>
          <StatCard
            title="Quality Trend"
            value={<TrendingIcon />}
            icon={<TrendingIcon />}
            color="info"
          />
        </Grid>
      </Grid>

      <Grid container spacing={3}>
        <Grid item xs={12} md={8}>
          <Paper sx={{ p: 3, background: '#1a1d35' }}>
            <Typography variant="h6" gutterBottom>
              Quality Trends (Last 30 Days)
            </Typography>
            <Box sx={{ height: 400 }}>
              {/* Placeholder for quality trends chart */}
              <Box 
                sx={{ 
                  height: '100%', 
                  display: 'flex', 
                  alignItems: 'center', 
                  justifyContent: 'center',
                  border: '2px dashed #2a2d4a',
                  borderRadius: 1,
                }}
              >
                <Typography color="text.secondary">
                  Quality trends chart will appear here
                </Typography>
              </Box>
            </Box>
          </Paper>
        </Grid>
        
        <Grid item xs={12} md={4}>
          <Paper sx={{ p: 3, background: '#1a1d35' }}>
            <Typography variant="h6" gutterBottom>
              Recent Activity
            </Typography>
            <Box sx={{ mt: 2 }}>
              <Box sx={{ mb: 2, display: 'flex', alignItems: 'center' }}>
                <Chip
                  label="Analysis Completed"
                  color="success"
                  variant="outlined"
                  size="small"
                  sx={{ mr: 1 }}
                />
                <Typography variant="body2" color="text.secondary">
                  Project Alpha - 2 min ago
                </Typography>
              </Box>
              
              <Box sx={{ mb: 2, display: 'flex', alignItems: 'center' }}>
                <Chip
                  label="PR Opened"
                  color="info"
                  variant="outlined"
                  size="small"
                  sx={{ mr: 1 }}
                />
                <Typography variant="body2" color="text.secondary">
                  Feature/auth-improvements - 15 min ago
                </Typography>
              </Box>
              
              <Box sx={{ mb: 2, display: 'flex', alignItems: 'center' }}>
                <Chip
                  label="Reviewer Assigned"
                  color="primary"
                  variant="outlined"
                  size="small"
                  sx={{ mr: 1 }}
                />
                <Typography variant="body2" color="text.secondary">
                  PR #156 - 1 hour ago
                </Typography>
              </Box>
            </Box>
          </Paper>
        </Grid>
      </Grid>
    </Box>
  );
};

export default Dashboard;