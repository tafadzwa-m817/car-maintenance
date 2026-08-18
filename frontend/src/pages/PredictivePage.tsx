import { Card } from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import type { PredictiveAlert } from '../types';

export default function PredictivePage() {
  const { data, loading, error } = useFetch<PredictiveAlert[]>(
    () => api.get('/api/predictive/alerts').then((r) => r.data),
    [],
  );

  const columns: GridColDef[] = [
    { field: 'severity', headerName: 'Severity', width: 120, renderCell: (p) => <StatusChip value={p.value as string} /> },
    { field: 'category', headerName: 'Category', width: 130 },
    { field: 'assetLabel', headerName: 'Asset', flex: 1, minWidth: 180 },
    { field: 'message', headerName: 'Message', flex: 1.6, minWidth: 240 },
    {
      field: 'percentOfInterval',
      headerName: '% interval',
      width: 110,
      renderCell: (p) => <>{p.value != null ? `${Math.round((p.value as number) * 100)}%` : '—'}</>,
    },
  ];

  return (
    <>
      <PageHeader title="Predictive Maintenance" subtitle="Forward-looking alerts from the rules engine" />
      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : (
        <Card>
          <DataGrid
            autoHeight
            rows={(data ?? []).map((a, i) => ({ id: i, ...a }))}
            columns={columns}
            pageSizeOptions={[10, 25, 50]}
            initialState={{ pagination: { paginationModel: { pageSize: 25 } } }}
            disableRowSelectionOnClick
          />
        </Card>
      )}
    </>
  );
}
