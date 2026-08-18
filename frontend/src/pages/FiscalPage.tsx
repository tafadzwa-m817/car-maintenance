import { Alert, Button, Card, Stack } from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import { dateTime, money } from '../format';
import type { FiscalReceipt } from '../types';

/** Tax-compliance receipts, and the retry queue for submissions that failed. */
export default function FiscalPage() {
  const { data, loading, error, reload } = useFetch<FiscalReceipt[]>(
    () => api.get('/api/fiscal/receipts').then((r) => r.data),
    [],
  );

  const act = async (fn: () => Promise<unknown>) => {
    try {
      await fn();
      reload();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const columns: GridColDef[] = [
    { field: 'invoiceId', headerName: 'Invoice', width: 100, renderCell: (p) => <>#{p.value as number}</> },
    {
      field: 'status',
      headerName: 'Status',
      width: 130,
      renderCell: (p) => <StatusChip value={p.value as string} />,
    },
    { field: 'deviceId', headerName: 'Device', width: 130 },
    { field: 'fiscalDayNumber', headerName: 'Day', width: 80 },
    { field: 'receiptNumber', headerName: 'Receipt', width: 100 },
    { field: 'verificationCode', headerName: 'Verification', width: 180 },
    {
      field: 'total',
      headerName: 'Total',
      width: 130,
      renderCell: (p) => <>{money(p.value as number)}</>,
    },
    { field: 'attempts', headerName: 'Attempts', width: 100 },
    {
      field: 'submittedAt',
      headerName: 'Submitted',
      width: 180,
      renderCell: (p) => <>{dateTime(p.value as string)}</>,
    },
    { field: 'errorMessage', headerName: 'Error', flex: 1, minWidth: 200 },
  ];

  const failed = (data ?? []).filter((r) => r.status === 'FAILED').length;

  return (
    <>
      <PageHeader
        title="Fiscalisation"
        subtitle="Tax-compliance receipts for invoices"
        action={
          <Stack direction="row" spacing={1}>
            <Button
              variant="outlined"
              disabled={failed === 0}
              onClick={() => act(() => api.post('/api/fiscal/retry-failed'))}
            >
              Retry {failed} failed
            </Button>
          </Stack>
        }
      />

      <Alert severity="info" sx={{ mb: 2 }}>
        Submission goes through a pluggable fiscal device client. Out of the box a local stub records
        receipts with deterministic numbering so the whole workflow is exercisable; point it at a
        certified device or an approved FDMS integration to complete the loop.
      </Alert>

      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : (
        <Card>
          <DataGrid
            autoHeight
            rows={data ?? []}
            columns={columns}
            pageSizeOptions={[10, 25, 50]}
            initialState={{ pagination: { paginationModel: { pageSize: 10 } } }}
            disableRowSelectionOnClick
          />
        </Card>
      )}
    </>
  );
}
