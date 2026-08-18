import { useState } from 'react';
import { Card, Stack, TextField } from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import type { CalendarEvent } from '../types';

function firstOfMonth(): string {
  const d = new Date();
  return new Date(d.getFullYear(), d.getMonth(), 1).toISOString().slice(0, 10);
}
function lastOfMonth(): string {
  const d = new Date();
  return new Date(d.getFullYear(), d.getMonth() + 1, 0).toISOString().slice(0, 10);
}

export default function CalendarPage() {
  const [from, setFrom] = useState(firstOfMonth());
  const [to, setTo] = useState(lastOfMonth());

  const { data, loading, error } = useFetch<CalendarEvent[]>(
    () => api.get('/api/calendar', { params: { from, to } }).then((r) => r.data),
    [from, to],
  );

  const columns: GridColDef[] = [
    { field: 'date', headerName: 'Date', width: 120 },
    { field: 'kind', headerName: 'Kind', width: 140, renderCell: (p) => <>{String(p.value).replace('_', ' ')}</> },
    { field: 'title', headerName: 'Title', flex: 1, minWidth: 200 },
    { field: 'detail', headerName: 'Detail', flex: 1.2, minWidth: 200 },
    { field: 'status', headerName: 'Status', width: 130, renderCell: (p) => <StatusChip value={p.value as string} /> },
    { field: 'assignee', headerName: 'Assignee', width: 150 },
  ];

  return (
    <>
      <PageHeader
        title="Schedule Calendar"
        subtitle="Work orders (by due date) and technician availability"
        action={
          <Stack direction="row" spacing={1}>
            <TextField
              size="small"
              type="date"
              label="From"
              InputLabelProps={{ shrink: true }}
              value={from}
              onChange={(e) => setFrom(e.target.value)}
            />
            <TextField
              size="small"
              type="date"
              label="To"
              InputLabelProps={{ shrink: true }}
              value={to}
              onChange={(e) => setTo(e.target.value)}
            />
          </Stack>
        }
      />
      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : (
        <Card>
          <DataGrid
            autoHeight
            rows={(data ?? []).map((e, i) => ({ ...e, id: `${e.kind}-${e.id}-${i}` }))}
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
