import React, { useState, useEffect } from 'react';
import {
  Box,
  Grid,
  Paper,
  Typography,
  FormControl,
  InputLabel,
  Select,
  MenuItem,
  Card,
  CardContent,
  CircularProgress,
} from '@mui/material';
import { Line } from 'react-chartjs-2';
import {
  Chart as ChartJS,
  CategoryScale,
  LinearScale,
  PointElement,
  LineElement,
  BarElement,
  ArcElement,
  Title,
  Tooltip,
  Legend,
} from 'chart.js';
import { useAppStore } from '../store/appStore';
import { analyticsApi, repositoryApi } from '../services/api';

ChartJS.register(
  CategoryScale,
  LinearScale,
  PointElement,
  LineElement,
  BarElement,
  ArcElement,
  Title,
  Tooltip,
  Legend
);

const Analytics: React.FC = () => {
  const { repositories, setRepositories, loading, setLoading } = useAppStore();
  const [selectedRepo, setSelectedRepo] = useState<number | ''>('');
  const [qualityData, setQualityData] = useState<any>(null);
  const [coverageData, setCoverageData] = useState<any>(null);
  const [metricsData, setMetricsData] = useState<any>(null);

  useEffect(() => {
    loadRepositories();
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (selectedRepo) {
      loadAnalyticsData(selectedRepo as number);
    }
  }, [selectedRepo]); // eslint-disable-line react-hooks/exhaustive-deps

  const loadRepositories = async () => {
    try {
      const response = await repositoryApi.getAll();
      setRepositories(response.data.content || []);
      if (response.data.content?.length > 0) {
        setSelectedRepo(response.data.content[0].id);
      }
    } catch (error) {
      console.error('Failed to load repositories', error);
    }
  };

  const loadAnalyticsData = async (repoId: number) => {
    try {
      setLoading(true);
      
      const [trendsResponse, summaryResponse] = await Promise.all([
        analyticsApi.getRepositoryTrends(repoId),
        analyticsApi.getQualitySummary(repoId),
      ]);

      const trends = trendsResponse.data;
      const summary = summaryResponse.data;

      setQualityData({
        labels: trends.map((t: any) => new Date(t.analysisCompletedAt).toLocaleDateString()),
        datasets: [
          {
            label: 'Quality Score',
            data: trends.map((t: any) => t.qualityScore),
            borderColor: '#1976d2',
            backgroundColor: 'rgba(25, 118, 210, 0.1)',
            tension: 0.4,
          },
        ],
      });

      setCoverageData({
        labels: trends.map((t: any) => new Date(t.analysisCompletedAt).toLocaleDateString()),
        datasets: [
          {
            label: 'Code Coverage %',
            data: trends.map((t: any) => t.codeCoverage),
            borderColor: '#2e7d32',
            backgroundColor: 'rgba(46, 125, 50, 0.1)',
            tension: 0.4,
          },
        ],
      });

      setMetricsData({
        summary,
        bugsTrend: trends.map((t: any) => ({ date: t.analysisCompletedAt, bugs: t.bugsCount })),
        debtTrend: trends.map((t: any) => ({ date: t.analysisCompletedAt, debt: t.technicalDebtMinutes })),
      });

    } catch (error) {
      console.error('Failed to load analytics data', error);
    } finally {
      setLoading(false);
    }
  };

  const chartOptions = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: {
        position: 'top' as const,
        labels: { color: '#fff' },
      },
      title: {
        display: true,
        color: '#fff',
      },
    },
    scales: {
      x: { ticks: { color: '#fff' }, grid: { color: '#2a2d4a' } },
      y: { ticks: { color: '#fff' }, grid: { color: '#2a2d4a' } },
    },
  };

  return (
    <Box>
      <Typography variant="h4" gutterBottom color="primary.main" sx={{ fontWeight: 'bold' }}>
        Code Quality Analytics
      </Typography>

      <Box sx={{ mb: 3 }}>
        <FormControl sx={{ minWidth: 300 }}>
          <InputLabel>Repository</InputLabel>
          <Select
            value={selectedRepo}
            label="Repository"
            onChange={(e) => setSelectedRepo(e.target.value as number | '')}
          >
            {repositories.map((repo) => (
              <MenuItem key={repo.id} value={repo.id}>
                {repo.name}
              </MenuItem>
            ))}
          </Select>
        </FormControl>
      </Box>

      {loading ? (
        <Box sx={{ display: 'flex', justifyContent: 'center', mt: 4 }}>
          <CircularProgress />
        </Box>
      ) : (
        <Grid container spacing={3}>
          {metricsData?.summary && (
            <Grid item xs={12}>
              <Grid container spacing={2}>
                <Grid item xs={12} sm={4}>
                  <Card>
                    <CardContent>
                      <Typography variant="h6" gutterBottom>
                        Avg Quality Score
                      </Typography>
                      <Typography variant="h3" color="primary.main">
                        {Math.round(metricsData.summary.averageQualityScore)}
                      </Typography>
                    </CardContent>
                  </Card>
                </Grid>
                <Grid item xs={12} sm={4}>
                  <Card>
                    <CardContent>
                      <Typography variant="h6" gutterBottom>
                        Code Coverage
                      </Typography>
                      <Typography variant="h3" color="success.main">
                        {Math.round(metricsData.summary.averageCodeCoverage)}%
                      </Typography>
                    </CardContent>
                  </Card>
                </Grid>
                <Grid item xs={12} sm={4}>
                  <Card>
                    <CardContent>
                      <Typography variant="h6" gutterBottom>
                        Technical Debt
                      </Typography>
                      <Typography variant="h3" color="warning.main">
                        {Math.round(metricsData.summary.totalTechnicalDebtMinutes / 60)}h
                      </Typography>
                    </CardContent>
                  </Card>
                </Grid>
              </Grid>
            </Grid>
          )}

          <Grid item xs={12} md={6}>
            <Paper sx={{ p: 3, height: 400 }}>
              <Typography variant="h6" gutterBottom>
                Quality Score Trend
              </Typography>
              {qualityData && (
                <Box sx={{ height: 320 }}>
                  <Line data={qualityData} options={chartOptions} />
                </Box>
              )}
            </Paper>
          </Grid>

          <Grid item xs={12} md={6}>
            <Paper sx={{ p: 3, height: 400 }}>
              <Typography variant="h6" gutterBottom>
                Code Coverage Trend
              </Typography>
              {coverageData && (
                <Box sx={{ height: 320 }}>
                  <Line data={coverageData} options={chartOptions} />
                </Box>
              )}
            </Paper>
          </Grid>
        </Grid>
      )}
    </Box>
  );
};

export default Analytics;