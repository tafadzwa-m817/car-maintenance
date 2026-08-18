import { Card, CardContent, Grid, Typography } from '@mui/material';
import { BarChart } from '@mui/x-charts/BarChart';
import { PieChart } from '@mui/x-charts/PieChart';
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatCard from '../components/StatCard';
import { money } from '../format';

interface DashboardData {
  workOrders: {
    total: number;
    byStatus: Record<string, number>;
    byPriority: Record<string, number>;
    averageLaborHours: number;
  };
  revenue: { revenuePaid: number; revenueOutstanding: number };
  partsBelowReorder: number;
  predictiveAlerts: number;
}

export default function DashboardPage() {
  const { data, loading, error } = useFetch<DashboardData>(
    () => api.get('/api/dashboard').then((r) => r.data),
    [],
  );

  const statusEntries = Object.entries(data?.workOrders.byStatus ?? {});
  const priorityEntries = Object.entries(data?.workOrders.byPriority ?? {});

  return (
    <>
      <PageHeader title="Dashboard" subtitle="Operational overview" />
      {error && <ErrorAlert error={error} />}
      {loading || !data ? (
        <Loading />
      ) : (
        <Grid container spacing={2}>
          <Grid item xs={6} md={3}>
            <StatCard label="Total work orders" value={data.workOrders.total} />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Revenue paid" value={money(data.revenue.revenuePaid)} color="success.main" />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Outstanding" value={money(data.revenue.revenueOutstanding)} color="warning.main" />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Predictive alerts" value={data.predictiveAlerts} color="error.main" />
          </Grid>

          <Grid item xs={12} md={7}>
            <Card>
              <CardContent>
                <Typography variant="h6" gutterBottom>
                  Work orders by status
                </Typography>
                {statusEntries.length ? (
                  <BarChart
                    height={300}
                    xAxis={[{ scaleType: 'band', data: statusEntries.map((e) => e[0]) }]}
                    series={[{ data: statusEntries.map((e) => e[1]), label: 'Count', color: '#1565c0' }]}
                  />
                ) : (
                  <Typography color="text.secondary">No data</Typography>
                )}
              </CardContent>
            </Card>
          </Grid>

          <Grid item xs={12} md={5}>
            <Card>
              <CardContent>
                <Typography variant="h6" gutterBottom>
                  By priority
                </Typography>
                {priorityEntries.length ? (
                  <PieChart
                    height={300}
                    series={[
                      {
                        data: priorityEntries.map((e, i) => ({ id: i, value: e[1], label: e[0] })),
                      },
                    ]}
                  />
                ) : (
                  <Typography color="text.secondary">No data</Typography>
                )}
              </CardContent>
            </Card>
          </Grid>
        </Grid>
      )}
    </>
  );
}
