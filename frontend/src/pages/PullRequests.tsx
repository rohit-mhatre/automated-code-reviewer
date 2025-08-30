import React, { useEffect, useState } from 'react';
import {
  Box,
  Typography,
  Card,
  CardContent,
  Grid,
  Chip,
  Button,
  TextField,
  InputAdornment,
  FormControl,
  InputLabel,
  Select,
  MenuItem,
  IconButton,
  CircularProgress,
} from '@mui/material';
import {
  Search as SearchIcon,
  Refresh as RefreshIcon,
  PlayArrow as AnalyzeIcon,
  Person as AssignIcon,
} from '@mui/icons-material';
import { useAppStore } from '../store/appStore';
import { pullRequestApi, repositoryApi } from '../services/api';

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
  repository: any;
  analysisResults?: any[];
}

const PullRequests: React.FC = () => {
  const { repositories, pullRequests, setPullRequests, loading, setLoading, setError } = useAppStore();
  const [searchTerm, setSearchTerm] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [repoFilter, setRepoFilter] = useState('');

  useEffect(() => {
    loadRepositories();
    loadPullRequests();
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const loadRepositories = async () => {
    try {
      const response = await repositoryApi.getAll();
      useAppStore.getState().setRepositories(response.data.content || []);
    } catch (error) {
      console.error('Failed to load repositories', error);
    }
  };

  const loadPullRequests = async () => {
    try {
      setLoading(true);
      const repoId = repoFilter ? parseInt(repoFilter) : undefined;
      const response = await pullRequestApi.getAll(0, 50, statusFilter, repoId);
      setPullRequests(response.data.content || []);
    } catch (error) {
      setError('Failed to load pull requests');
    } finally {
      setLoading(false);
    }
  };

  const handleTriggerAnalysis = async (prId: number) => {
    try {
      await pullRequestApi.triggerAnalysis(prId);
      loadPullRequests();
    } catch (error) {
      setError('Failed to trigger analysis');
    }
  };

  const handleAssignReviewers = async (prId: number) => {
    try {
      await pullRequestApi.assignReviewers(prId);
      loadPullRequests();
    } catch (error) {
      setError('Failed to assign reviewers');
    }
  };


  const getStatusColor = (status: string) => {
    switch (status) {
      case 'OPEN': return 'success';
      case 'MERGED': return 'primary';
      case 'CLOSED': return 'default';
      case 'DRAFT': return 'warning';
      default: return 'default';
    }
  };

  const getQualityScore = (pr: PullRequest) => {
    const latestAnalysis = pr.analysisResults?.find(r => r.status === 'COMPLETED');
    return latestAnalysis?.qualityScore;
  };

  const formatDate = (dateString: string) => {
    return new Date(dateString).toLocaleDateString();
  };

  return (
    <Box>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 3 }}>
        <Typography variant="h4" color="primary.main" sx={{ fontWeight: 'bold' }}>
          Pull Requests
        </Typography>
        
        <IconButton onClick={loadPullRequests} color="primary">
          <RefreshIcon />
        </IconButton>
      </Box>

      <Box sx={{ display: 'flex', gap: 2, mb: 3, flexWrap: 'wrap' }}>
        <TextField
          placeholder="Search pull requests..."
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
          InputProps={{
            startAdornment: (
              <InputAdornment position="start">
                <SearchIcon />
              </InputAdornment>
            ),
          }}
          sx={{ minWidth: 300 }}
        />
        
        <FormControl sx={{ minWidth: 150 }}>
          <InputLabel>Status</InputLabel>
          <Select
            value={statusFilter}
            label="Status"
            onChange={(e) => setStatusFilter(e.target.value)}
          >
            <MenuItem value="">All</MenuItem>
            <MenuItem value="OPEN">Open</MenuItem>
            <MenuItem value="MERGED">Merged</MenuItem>
            <MenuItem value="CLOSED">Closed</MenuItem>
            <MenuItem value="DRAFT">Draft</MenuItem>
          </Select>
        </FormControl>
        
        <FormControl sx={{ minWidth: 200 }}>
          <InputLabel>Repository</InputLabel>
          <Select
            value={repoFilter}
            label="Repository"
            onChange={(e) => setRepoFilter(e.target.value)}
          >
            <MenuItem value="">All Repositories</MenuItem>
            {repositories.map((repo) => (
              <MenuItem key={repo.id} value={repo.id.toString()}>
                {repo.name}
              </MenuItem>
            ))}
          </Select>
        </FormControl>
        
        <Button variant="contained" onClick={loadPullRequests}>
          Apply Filters
        </Button>
      </Box>

      {loading ? (
        <Box sx={{ display: 'flex', justifyContent: 'center', mt: 4 }}>
          <CircularProgress />
        </Box>
      ) : (
        <Grid container spacing={3}>
          {pullRequests.map((pr: PullRequest) => (
            <Grid item xs={12} key={pr.id}>
              <Card sx={{ background: '#1a1d35' }}>
                <CardContent>
                  <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'start', mb: 2 }}>
                    <Box>
                      <Typography variant="h6" color="primary.main">
                        #{pr.prNumber} {pr.title}
                      </Typography>
                      <Typography variant="body2" color="text.secondary">
                        {pr.repository?.name} • {pr.sourceBranch} → {pr.targetBranch}
                      </Typography>
                    </Box>
                    
                    <Box sx={{ display: 'flex', gap: 1, alignItems: 'center' }}>
                      <Chip
                        label={pr.status}
                        color={getStatusColor(pr.status) as any}
                        size="small"
                      />
                      {getQualityScore(pr) && (
                        <Chip
                          label={`Quality: ${Math.round(getQualityScore(pr)!)}`}
                          color="info"
                          size="small"
                        />
                      )}
                    </Box>
                  </Box>
                  
                  <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
                    By {pr.authorUsername} • Created {formatDate(pr.createdAt)}
                  </Typography>
                  
                  {pr.description && (
                    <Typography variant="body2" sx={{ mb: 2, maxHeight: 60, overflow: 'hidden' }}>
                      {pr.description.substring(0, 200)}
                      {pr.description.length > 200 && '...'}
                    </Typography>
                  )}
                  
                  <Box sx={{ display: 'flex', gap: 1, mt: 2 }}>
                    <Button
                      size="small"
                      variant="outlined"
                      startIcon={<AnalyzeIcon />}
                      onClick={() => handleTriggerAnalysis(pr.id)}
                    >
                      Analyze
                    </Button>
                    <Button
                      size="small"
                      variant="outlined"
                      startIcon={<AssignIcon />}
                      onClick={() => handleAssignReviewers(pr.id)}
                    >
                      Assign Reviewers
                    </Button>
                  </Box>
                </CardContent>
              </Card>
            </Grid>
          ))}
        </Grid>
      )}

    </Box>
  );
};

export default PullRequests;