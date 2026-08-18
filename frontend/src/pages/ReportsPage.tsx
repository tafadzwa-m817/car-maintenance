import { Card, CardContent, Grid, Typography } from '@mui/material';
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';

function ObjectView({ data }: { data: Record<string, unknown> }) {
  return (
    <>
      {Object.entries(data).map(([k, v]) => {
        if (v && typeof v === 'object' && !Array.isArray(v)) {
          return (
            <div key={k} style={{ marginBottom: 8 }}>
              <Typography variant="subtitle2">{k}</Typography>
              {Object.entries(v as Record<string, unknown>).map(([k2, v2]) => (
                <Typography key={k2} variant="body2" color="text.secondary">
                  {k2}: {String(v2)}
                </Typography>
              ))}
            </div>
          );
        }
        if (Array.isArray(v)) {
          return (
            <Typography key={k} variant="body2">
              {k}: {v.length} item(s)
            </Typography>
          );
        }
        return (
          <Typography key={k} variant="body2">
            <strong>{k}:</strong> {String(v)}
          </Typography>
        );
      })}
    </>
  );
}

function ReportCard({ title, url }: { title: string; url: string }) {
  const { data, loading, error } = useFetch<Record<string, unknown>>(
    () => api.get(url).then((r) => r.data),
    [url],
  );
  return (
    <Card sx={{ height: '100%' }}>
      <CardContent>
        <Typography variant="h6" gutterBottom>
          {title}
        </Typography>
        {error && <ErrorAlert error={error} />}
        {loading || !data ? <Loading /> : <ObjectView data={data} />}
      </CardContent>
    </Card>
  );
}

export default function ReportsPage() {
  return (
    <>
      <PageHeader title="Reports" subtitle="Operational and financial summaries" />
      <Grid container spacing={2}>
        <Grid item xs={12} md={4}>
          <ReportCard title="Work orders" url="/api/reports/work-orders" />
        </Grid>
        <Grid item xs={12} md={4}>
          <ReportCard title="Revenue" url="/api/reports/revenue" />
        </Grid>
        <Grid item xs={12} md={4}>
          <ReportCard title="Inventory valuation" url="/api/reports/inventory-valuation" />
        </Grid>
      </Grid>
    </>
  );
}
