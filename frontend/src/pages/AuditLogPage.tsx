import { useState } from 'react';
import { Button, Card, MenuItem, Stack, TextField } from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import { dateTime } from '../format';
import type { AuditLog, Page } from '../types';

/** Entity families worth filtering by; the API accepts any value. */
const ENTITY_TYPES = [
  'Invoice',
  'Quotation',
  'WorkOrder',
  'Vehicle',
  'SparePart',
  'PurchaseOrder',
  'Supplier',
  'Branch',
  'User',
];

export default function AuditLogPage() {
  const [entityType, setEntityType] = useState('');
  const [action, setAction] = useState('');
  const [applied, setApplied] = useState({ entityType: '', action: '' });
  const [paginationModel, setPaginationModel] = useState({ page: 0, pageSize: 25 });

  const { data, loading, error } = useFetch<Page<AuditLog>>(
    () =>
      api
        .get('/api/audit', {
          params: {
            entityType: applied.entityType || undefined,
            action: applied.action || undefined,
            page: paginationModel.page,
            size: paginationModel.pageSize,
          },
        })
        .then((r) => r.data),
    [applied, paginationModel],
  );

  const columns: GridColDef[] = [
    { field: 'createdAt', headerName: 'When', width: 180, renderCell: (p) => <>{dateTime(p.value as string)}</> },
    { field: 'actorUsername', headerName: 'Who', width: 130 },
    { field: 'action', headerName: 'Action', width: 240 },
    { field: 'entityType', headerName: 'Entity', width: 130 },
    { field: 'entityId', headerName: 'Id', width: 80 },
    { field: 'detail', headerName: 'Detail', flex: 1, minWidth: 260 },
  ];

  return (
    <>
      <PageHeader
        title="Audit Trail"
        subtitle="Append-only record of privileged changes. Nothing here can be edited or removed."
      />

      <Card sx={{ p: 2, mb: 2 }}>
        <Stack direction="row" spacing={2} alignItems="center" flexWrap="wrap" useFlexGap>
          <TextField
            select
            label="Entity type"
            size="small"
            sx={{ width: 200 }}
            value={entityType}
            onChange={(e) => setEntityType(e.target.value)}
          >
            <MenuItem value="">All</MenuItem>
            {ENTITY_TYPES.map((t) => (
              <MenuItem key={t} value={t}>
                {t}
              </MenuItem>
            ))}
          </TextField>
          <TextField
            label="Action"
            size="small"
            placeholder="e.g. PAYMENT_RECORDED"
            sx={{ width: 260 }}
            value={action}
            onChange={(e) => setAction(e.target.value)}
          />
          <Button
            variant="contained"
            onClick={() => {
              setPaginationModel((m) => ({ ...m, page: 0 }));
              setApplied({ entityType, action });
            }}
          >
            Apply
          </Button>
          <Button
            onClick={() => {
              setEntityType('');
              setAction('');
              setPaginationModel((m) => ({ ...m, page: 0 }));
              setApplied({ entityType: '', action: '' });
            }}
          >
            Clear
          </Button>
        </Stack>
      </Card>

      {error && <ErrorAlert error={error} />}
      {loading && !data ? (
        <Loading />
      ) : (
        <Card>
          <DataGrid
            autoHeight
            rows={data?.content ?? []}
            columns={columns}
            rowCount={data?.totalElements ?? 0}
            paginationMode="server"
            paginationModel={paginationModel}
            onPaginationModelChange={setPaginationModel}
            pageSizeOptions={[25, 50, 100]}
            loading={loading}
            disableRowSelectionOnClick
          />
        </Card>
      )}
    </>
  );
}
