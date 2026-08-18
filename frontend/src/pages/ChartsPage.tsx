import { Card, CardContent, Grid, Typography } from '@mui/material';
import { BarChart } from '@mui/x-charts/BarChart';
import { PieChart } from '@mui/x-charts/PieChart';
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import type { ChartSeries } from '../types';

function useSeries(url: string) {
  return useFetch<ChartSeries>(() => api.get(url).then((r) => r.data), [url]);
}

function BarCard({ url }: { url: string }) {
  const { data, loading, error } = useSeries(url);
  return (
    <Card>
      <CardContent>
        {error && <ErrorAlert error={error} />}
        {loading || !data ? (
          <Loading />
        ) : (
          <>
            <Typography variant="h6" gutterBottom>
              {data.name}
            </Typography>
            <BarChart
              height={300}
              xAxis={[{ scaleType: 'band', data: data.points.map((p) => p.label) }]}
              series={[{ data: data.points.map((p) => p.value), color: '#1565c0' }]}
            />
          </>
        )}
      </CardContent>
    </Card>
  );
}

function PieCard({ url }: { url: string }) {
  const { data, loading, error } = useSeries(url);
  return (
    <Card>
      <CardContent>
        {error && <ErrorAlert error={error} />}
        {loading || !data ? (
          <Loading />
        ) : (
          <>
            <Typography variant="h6" gutterBottom>
              {data.name}
            </Typography>
            <PieChart
              height={300}
              series={[
                { data: data.points.map((p, i) => ({ id: i, value: p.value, label: p.label })) },
              ]}
            />
          </>
        )}
      </CardContent>
    </Card>
  );
}

export default function ChartsPage() {
  return (
    <>
      <PageHeader title="Charts" subtitle="Visual analytics" />
      <Grid container spacing={2}>
        <Grid item xs={12} md={6}>
          <BarCard url="/api/charts/work-orders-by-status" />
        </Grid>
        <Grid item xs={12} md={6}>
          <PieCard url="/api/charts/work-orders-by-priority" />
        </Grid>
        <Grid item xs={12}>
          <BarCard url="/api/charts/revenue-by-status" />
        </Grid>
      </Grid>
    </>
  );
}
