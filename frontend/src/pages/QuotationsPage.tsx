import { useState } from 'react';
import {
  Button,
  Card,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
  Stack,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import DeleteIcon from '@mui/icons-material/Delete';
import AddIcon from '@mui/icons-material/Add';
import SendIcon from '@mui/icons-material/Send';
import PictureAsPdfIcon from '@mui/icons-material/PictureAsPdf';
import CheckCircleIcon from '@mui/icons-material/CheckCircle';
import CancelIcon from '@mui/icons-material/Cancel';
import { api, errorMessage, openProtectedFile } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { useAuth } from '../auth/AuthContext';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import { dateOnly, money } from '../format';
import type { LineItem, Quotation } from '../types';

export default function QuotationsPage() {
  const { hasRole } = useAuth();
  const isStaff = hasRole('ADMIN', 'MANAGER');
  const { data, loading, error, reload } = useFetch<Quotation[]>(
    () => api.get('/api/quotations').then((r) => r.data),
    [],
  );
  const [createOpen, setCreateOpen] = useState(false);

  const act = async (fn: () => Promise<unknown>) => {
    try {
      await fn();
      reload();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  /** A customer may only decide on a quote that has been sent and is still open. */
  const decidable = (q: Quotation) =>
    q.status === 'SENT' && (!q.validUntil || new Date(q.validUntil) >= new Date());

  const columns: GridColDef[] = [
    { field: 'id', headerName: 'ID', width: 70 },
    { field: 'customerUserId', headerName: 'Customer', width: 100 },
    { field: 'title', headerName: 'Title', flex: 1, minWidth: 150 },
    { field: 'total', headerName: 'Total', width: 110, renderCell: (p) => <>{money(p.value as number)}</> },
    {
      field: 'status',
      headerName: 'Status',
      width: 130,
      renderCell: (p) => <StatusChip value={p.value as string} />,
    },
    {
      field: 'validUntil',
      headerName: 'Valid until',
      width: 120,
      renderCell: (p) => <>{dateOnly(p.value as string)}</>,
    },
    {
      field: 'workOrderId',
      headerName: 'Work order',
      width: 110,
      renderCell: (p) => <>{p.value ? `#${p.value}` : '—'}</>,
    },
    {
      field: '__actions',
      headerName: 'Actions',
      width: 300,
      sortable: false,
      renderCell: (p) => {
        const quotation = p.row as Quotation;
        return (
          <Stack direction="row" spacing={0.5} alignItems="center">
            <Tooltip title="Open PDF">
              <IconButton
                size="small"
                onClick={() => openProtectedFile(`/api/quotations/${quotation.id}/pdf`)}
              >
                <PictureAsPdfIcon fontSize="small" />
              </IconButton>
            </Tooltip>

            {isStaff && quotation.status === 'DRAFT' && (
              <Button
                size="small"
                startIcon={<SendIcon />}
                onClick={() => act(() => api.post(`/api/quotations/${quotation.id}/send`))}
              >
                Send
              </Button>
            )}

            {decidable(quotation) && (
              <>
                <Button
                  size="small"
                  color="success"
                  startIcon={<CheckCircleIcon />}
                  onClick={() => act(() => api.post(`/api/quotations/${quotation.id}/accept`))}
                >
                  Accept
                </Button>
                <Button
                  size="small"
                  color="error"
                  startIcon={<CancelIcon />}
                  onClick={() => {
                    const reason = window.prompt('Why are you declining this quotation? (optional)');
                    // A cancelled prompt returns null; an empty string is a valid "no reason".
                    if (reason === null) return;
                    act(() =>
                      api.post(`/api/quotations/${quotation.id}/reject`, { reason: reason || null }),
                    );
                  }}
                >
                  Decline
                </Button>
              </>
            )}

            {isStaff && quotation.status === 'ACCEPTED' && (
              <Button
                size="small"
                onClick={() => act(() => api.post(`/api/invoices/from-quotation/${quotation.id}`))}
              >
                → Invoice
              </Button>
            )}
          </Stack>
        );
      },
    },
  ];

  return (
    <>
      <PageHeader
        title="Quotations"
        subtitle="Estimates, customer approval and PDF delivery"
        action={
          isStaff && (
            <Button variant="contained" onClick={() => setCreateOpen(true)}>
              New quotation
            </Button>
          )
        }
      />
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

      {createOpen && (
        <CreateQuotationDialog
          onClose={() => setCreateOpen(false)}
          onDone={() => {
            setCreateOpen(false);
            reload();
          }}
        />
      )}
    </>
  );
}

function CreateQuotationDialog({ onClose, onDone }: { onClose: () => void; onDone: () => void }) {
  const [customerUserId, setCustomerUserId] = useState('');
  const [title, setTitle] = useState('');
  const [taxRate, setTaxRate] = useState('0');
  const [validUntil, setValidUntil] = useState('');
  const [lines, setLines] = useState<LineItem[]>([{ description: '', quantity: 1, unitPrice: 0 }]);
  const [err, setErr] = useState<string | null>(null);

  const setLine = (i: number, key: keyof LineItem, value: string) => {
    setLines((cur) =>
      cur.map((l, idx) =>
        idx === i
          ? { ...l, [key]: key === 'description' ? value : Number(value) }
          : l,
      ),
    );
  };

  const save = async () => {
    setErr(null);
    try {
      await api.post('/api/quotations', {
        customerUserId: Number(customerUserId),
        title,
        taxRate: taxRate ? Number(taxRate) : 0,
        validUntil: validUntil || null,
        lines,
      });
      onDone();
    } catch (e) {
      setErr(errorMessage(e));
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>New quotation</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <Stack direction="row" spacing={2}>
            <TextField label="Customer user id" type="number" value={customerUserId} onChange={(e) => setCustomerUserId(e.target.value)} />
            <TextField label="Title" fullWidth value={title} onChange={(e) => setTitle(e.target.value)} />
          </Stack>
          <Stack direction="row" spacing={2}>
            <TextField label="Tax rate %" type="number" value={taxRate} onChange={(e) => setTaxRate(e.target.value)} />
            <TextField label="Valid until" type="date" InputLabelProps={{ shrink: true }} value={validUntil} onChange={(e) => setValidUntil(e.target.value)} />
          </Stack>

          <Typography variant="subtitle2">Line items</Typography>
          {lines.map((l, i) => (
            <Stack key={i} direction="row" spacing={1} alignItems="center">
              <TextField label="Description" fullWidth value={l.description} onChange={(e) => setLine(i, 'description', e.target.value)} />
              <TextField label="Qty" type="number" sx={{ width: 90 }} value={l.quantity} onChange={(e) => setLine(i, 'quantity', e.target.value)} />
              <TextField label="Unit price" type="number" sx={{ width: 120 }} value={l.unitPrice} onChange={(e) => setLine(i, 'unitPrice', e.target.value)} />
              <IconButton color="error" onClick={() => setLines((cur) => cur.filter((_, idx) => idx !== i))}>
                <DeleteIcon />
              </IconButton>
            </Stack>
          ))}
          <Button
            startIcon={<AddIcon />}
            onClick={() => setLines((cur) => [...cur, { description: '', quantity: 1, unitPrice: 0 }])}
          >
            Add line
          </Button>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={save}>
          Create
        </Button>
      </DialogActions>
    </Dialog>
  );
}
