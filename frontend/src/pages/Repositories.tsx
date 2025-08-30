import React, { useEffect, useState } from 'react';
import {
  Box,
  Typography,
  Card,
  CardContent,
  Grid,
  Chip,
  Button,
  IconButton,
  TextField,
  InputAdornment,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  CircularProgress,
} from '@mui/material';
import {
  Search as SearchIcon,
  Add as AddIcon,
  Refresh as RefreshIcon,
  Analytics as AnalyticsIcon,
} from '@mui/icons-material';
import { useAppStore } from '../store/appStore';
import { repositoryApi } from '../services/api';

interface Repository {
  id: number;
  name: string;
  gitUrl: string;
  defaultBranch: string;
  status: string;
  createdAt: string;
  lastAnalyzedAt?: string;
}

const Repositories: React.FC = () => {
  const { repositories, setRepositories, loading, setLoading, setError } = useAppStore();
  const [searchTerm, setSearchTerm] = useState('');
  const [dialogOpen, setDialogOpen] = useState(false);
  const [newRepo, setNewRepo] = useState({ name: '', gitUrl: '', defaultBranch: 'main' });

  useEffect(() => {
    loadRepositories();
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const loadRepositories = async () => {
    try {
      setLoading(true);
      const response = await repositoryApi.getAll(0, 50, searchTerm);
      setRepositories(response.data.content || []);
    } catch (error) {
      setError('Failed to load repositories');
    } finally {
      setLoading(false);
    }
  };

  const handleCreateRepository = async () => {
    try {
      await repositoryApi.create(newRepo);
      setDialogOpen(false);
      setNewRepo({ name: '', gitUrl: '', defaultBranch: 'main' });
      loadRepositories();
    } catch (error) {
      setError('Failed to create repository');
    }
  };

  const getStatusColor = (status: string) => {
    switch (status) {
      case 'ACTIVE': return 'success';
      case 'ANALYZING': return 'warning';
      case 'ERROR': return 'error';
      default: return 'default';
    }
  };

  const formatDate = (dateString: string) => {
    return new Date(dateString).toLocaleDateString();
  };

  return (
    <Box>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 3 }}>
        <Typography variant="h4" color="primary.main" sx={{ fontWeight: 'bold' }}>
          Repositories
        </Typography>
        
        <Box sx={{ display: 'flex', gap: 2 }}>
          <TextField
            placeholder="Search repositories..."
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            onKeyPress={(e) => e.key === 'Enter' && loadRepositories()}
            InputProps={{
              startAdornment: (
                <InputAdornment position="start">
                  <SearchIcon />
                </InputAdornment>
              ),
            }}
            sx={{ minWidth: 300 }}
          />
          <IconButton onClick={loadRepositories} color="primary">
            <RefreshIcon />
          </IconButton>
          <Button
            variant="contained"
            startIcon={<AddIcon />}
            onClick={() => setDialogOpen(true)}
          >
            Add Repository
          </Button>
        </Box>
      </Box>

      {loading ? (
        <Box sx={{ display: 'flex', justifyContent: 'center', mt: 4 }}>
          <CircularProgress />
        </Box>
      ) : (
        <Grid container spacing={3}>
          {repositories.map((repo: Repository) => (
            <Grid item xs={12} md={6} lg={4} key={repo.id}>
              <Card sx={{ height: '100%', background: '#1a1d35' }}>
                <CardContent>
                  <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'start', mb: 2 }}>
                    <Typography variant="h6" color="primary.main">
                      {repo.name}
                    </Typography>
                    <Chip
                      label={repo.status}
                      color={getStatusColor(repo.status) as any}
                      size="small"
                    />
                  </Box>
                  
                  <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
                    {repo.gitUrl}
                  </Typography>
                  
                  <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
                    Default branch: {repo.defaultBranch}
                  </Typography>
                  
                  <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
                    Created: {formatDate(repo.createdAt)}
                  </Typography>
                  
                  {repo.lastAnalyzedAt && (
                    <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
                      Last analyzed: {formatDate(repo.lastAnalyzedAt)}
                    </Typography>
                  )}
                  
                  <Box sx={{ display: 'flex', gap: 1, mt: 2 }}>
                    <Button
                      size="small"
                      variant="outlined"
                      startIcon={<AnalyticsIcon />}
                      onClick={() => {/* Navigate to analytics for this repo */}}
                    >
                      View Analytics
                    </Button>
                  </Box>
                </CardContent>
              </Card>
            </Grid>
          ))}
        </Grid>
      )}

      <Dialog open={dialogOpen} onClose={() => setDialogOpen(false)} maxWidth="md" fullWidth>
        <DialogTitle>Add New Repository</DialogTitle>
        <DialogContent>
          <Box sx={{ display: 'flex', flexDirection: 'column', gap: 2, mt: 1 }}>
            <TextField
              label="Repository Name"
              value={newRepo.name}
              onChange={(e) => setNewRepo({ ...newRepo, name: e.target.value })}
              fullWidth
            />
            <TextField
              label="Git URL"
              value={newRepo.gitUrl}
              onChange={(e) => setNewRepo({ ...newRepo, gitUrl: e.target.value })}
              placeholder="https://github.com/user/repo.git"
              fullWidth
            />
            <TextField
              label="Default Branch"
              value={newRepo.defaultBranch}
              onChange={(e) => setNewRepo({ ...newRepo, defaultBranch: e.target.value })}
              fullWidth
            />
          </Box>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDialogOpen(false)}>Cancel</Button>
          <Button onClick={handleCreateRepository} variant="contained">
            Create Repository
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
};

export default Repositories;