import { Grid, Typography } from '@mui/material';
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { useAuth } from '../auth/AuthContext';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatCard from '../components/StatCard';

function humanize(key: string): string {
  return key
    .replace(/([A-Z])/g, ' $1')
    .replace(/^./, (c) => c.toUpperCase())
    .trim();
}

export default function HomePage() {
  const { user } = useAuth();
  const { data, loading, error } = useFetch<Record<string, unknown>>(
    () => api.get('/api/dashboard/home').then((r) => r.data),
    [],
  );

  return (
    <>
      <PageHeader title={`Welcome, ${user?.fullName ?? ''}`} subtitle="Here's your snapshot." />
      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : (
        <Grid container spacing={2}>
          {Object.entries(data ?? {})
            .filter(([, v]) => typeof v === 'number')
            .map(([key, value]) => (
              <Grid item xs={12} sm={6} md={3} key={key}>
                <StatCard label={humanize(key)} value={value as number} />
              </Grid>
            ))}
          {data && (
            <Grid item xs={12}>
              <Typography variant="caption" color="text.secondary">
                Scope: {String(data.scope ?? '')}
              </Typography>
            </Grid>
          )}
        </Grid>
      )}
    </>
  );
}
