import { Card, CardContent, Grid, Typography } from '@mui/material';
import { BarChart } from '@mui/x-charts/BarChart';
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatCard from '../components/StatCard';
import { money } from '../format';

interface Income {
  invoiceCount: number;
  revenuePaid: number;
  revenueOutstanding: number;
  revenueCancelled: number;
  revenueBilledTotal: number;
}

export default function IncomePage() {
  const { data, loading, error } = useFetch<Income>(
    () => api.get('/api/dashboard/income').then((r) => r.data),
    [],
  );

  return (
    <>
      <PageHeader title="Income Dashboard" subtitle="Revenue at a glance" />
      {error && <ErrorAlert error={error} />}
      {loading || !data ? (
        <Loading />
      ) : (
        <Grid container spacing={2}>
          <Grid item xs={6} md={3}>
            <StatCard label="Invoices" value={data.invoiceCount} />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Paid" value={money(data.revenuePaid)} color="success.main" />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Outstanding" value={money(data.revenueOutstanding)} color="warning.main" />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Billed total" value={money(data.revenueBilledTotal)} />
          </Grid>
          <Grid item xs={12}>
            <Card>
              <CardContent>
                <Typography variant="h6" gutterBottom>
                  Revenue breakdown
                </Typography>
                <BarChart
                  height={320}
                  xAxis={[{ scaleType: 'band', data: ['Paid', 'Outstanding', 'Cancelled'] }]}
                  series={[
                    {
                      data: [data.revenuePaid, data.revenueOutstanding, data.revenueCancelled],
                      label: 'Amount',
                      color: '#00897b',
                    },
                  ]}
                />
              </CardContent>
            </Card>
          </Grid>
        </Grid>
      )}
    </>
  );
}
