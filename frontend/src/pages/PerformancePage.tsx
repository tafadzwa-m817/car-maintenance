import { Card, Grid, Typography } from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatCard from '../components/StatCard';
import { money } from '../format';
import type { PerformanceReport } from '../types';

export default function PerformancePage() {
  const { data, loading, error } = useFetch<PerformanceReport>(
    () => api.get('/api/performance').then((r) => r.data),
    [],
  );

  const columns: GridColDef[] = [
    { field: 'name', headerName: 'Technician', flex: 1, minWidth: 160 },
    { field: 'assigned', headerName: 'Assigned', width: 110 },
    { field: 'inProgress', headerName: 'In progress', width: 120 },
    { field: 'completed', headerName: 'Completed', width: 110 },
    { field: 'onTime', headerName: 'On time', width: 100 },
    { field: 'late', headerName: 'Late', width: 90 },
    {
      field: 'onTimeRate',
      headerName: 'On-time %',
      width: 110,
      // Null when the technician has no completed job that carried a due date.
      renderCell: (p) => <>{p.value == null ? '—' : `${p.value}%`}</>,
    },
    {
      field: 'averageTurnaroundHours',
      headerName: 'Avg turnaround',
      width: 150,
      renderCell: (p) => <>{p.value == null ? '—' : `${p.value} h`}</>,
    },
  ];

  return (
    <>
      <PageHeader title="Performance Analysis" subtitle="Throughput, delivery against promised dates, and revenue" />
      {error && <ErrorAlert error={error} />}
      {loading || !data ? (
        <Loading />
      ) : (
        <Grid container spacing={2}>
          <Grid item xs={6} md={3}>
            <StatCard label="Total work orders" value={data.totalWorkOrders} />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Revenue paid" value={money(data.revenuePaid)} color="success.main" />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Outstanding" value={money(data.revenueOutstanding)} color="warning.main" />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Technicians" value={data.technicians.length} />
          </Grid>

          <Grid item xs={6} md={3}>
            <StatCard
              label="On-time completion"
              value={data.sla.onTimeRate == null ? '—' : `${data.sla.onTimeRate}%`}
              color="success.main"
            />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Completed late" value={data.sla.late} color="error.main" />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard
              label="Avg turnaround"
              value={data.sla.averageTurnaroundHours == null ? '—' : `${data.sla.averageTurnaroundHours} h`}
            />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Warranty claims" value={data.sla.warrantyClaims} color="warning.main" />
          </Grid>

          <Grid item xs={12}>
            <Typography variant="body2" color="text.secondary">
              On-time is measured over the {data.sla.measured} completed work order(s) that carried a
              promised date, out of {data.sla.completed} completed in total.
            </Typography>
          </Grid>

          <Grid item xs={12}>
            <Card>
              <DataGrid
                autoHeight
                rows={data.technicians}
                columns={columns}
                getRowId={(r) => r.technicianUserId}
                hideFooter
                disableRowSelectionOnClick
              />
            </Card>
          </Grid>
        </Grid>
      )}
    </>
  );
}
