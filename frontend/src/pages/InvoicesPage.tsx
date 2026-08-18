import { useState } from 'react';
import {
  Button,
  Card,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
  MenuItem,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import PictureAsPdfIcon from '@mui/icons-material/PictureAsPdf';
import EmailIcon from '@mui/icons-material/Email';
import PaymentsIcon from '@mui/icons-material/Payments';
import DeleteIcon from '@mui/icons-material/Delete';
import { api, errorMessage, openProtectedFile } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { useAuth } from '../auth/AuthContext';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import AttachmentsPanel from '../components/AttachmentsPanel';
import { dateOnly, dateTime, money } from '../format';
import type { Invoice, Payment, PaymentMethod } from '../types';

const METHODS: PaymentMethod[] = [
  'CASH',
  'BANK_TRANSFER',
  'MOBILE_MONEY',
  'CARD',
  'CHEQUE',
  'CREDIT_NOTE',
  'OTHER',
];

export default function InvoicesPage() {
  const { hasRole } = useAuth();
  const isStaff = hasRole('ADMIN', 'MANAGER');
  const isAdmin = hasRole('ADMIN');

  const { data, loading, error, reload } = useFetch<Invoice[]>(
    () => api.get('/api/invoices').then((r) => r.data),
    [],
  );
  const [genOpen, setGenOpen] = useState(false);
  const [paying, setPaying] = useState<Invoice | null>(null);
  const [viewing, setViewing] = useState<Invoice | null>(null);

  const act = async (fn: () => Promise<unknown>) => {
    try {
      await fn();
      reload();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const columns: GridColDef[] = [
    { field: 'id', headerName: 'ID', width: 70 },
    { field: 'customerUserId', headerName: 'Customer', width: 100 },
    { field: 'workOrderId', headerName: 'WO', width: 70 },
    {
      field: 'status',
      headerName: 'Status',
      width: 140,
      renderCell: (p) => <StatusChip value={p.value as string} />,
    },
    { field: 'total', headerName: 'Total', width: 110, renderCell: (p) => <>{money(p.value as number)}</> },
    { field: 'amountPaid', headerName: 'Paid', width: 110, renderCell: (p) => <>{money(p.value as number)}</> },
    { field: 'balance', headerName: 'Balance', width: 110, renderCell: (p) => <>{money(p.value as number)}</> },
    { field: 'dueDate', headerName: 'Due', width: 110, renderCell: (p) => <>{dateOnly(p.value as string)}</> },
    {
      field: '__actions',
      headerName: 'Actions',
      width: 240,
      sortable: false,
      renderCell: (p) => {
        const invoice = p.row as Invoice;
        return (
          <Stack direction="row" spacing={0.5} alignItems="center">
            <Tooltip title="Open PDF">
              <IconButton size="small" onClick={() => openProtectedFile(`/api/invoices/${invoice.id}/pdf`)}>
                <PictureAsPdfIcon fontSize="small" />
              </IconButton>
            </Tooltip>
            <Tooltip title="Payments">
              <IconButton size="small" onClick={() => setViewing(invoice)}>
                <PaymentsIcon fontSize="small" />
              </IconButton>
            </Tooltip>
            {isStaff && (
              <Tooltip title="Email the PDF to the customer">
                <IconButton
                  size="small"
                  onClick={() =>
                    act(async () => {
                      const { data: result } = await api.post(`/api/invoices/${invoice.id}/email`);
                      alert(`Sent to ${result.sentTo}`);
                    })
                  }
                >
                  <EmailIcon fontSize="small" />
                </IconButton>
              </Tooltip>
            )}
            {isStaff && invoice.balance > 0 && invoice.status !== 'CANCELLED' && (
              <Button size="small" color="success" onClick={() => setPaying(invoice)}>
                Pay
              </Button>
            )}
            {isAdmin && invoice.status !== 'CANCELLED' && invoice.amountPaid === 0 && (
              <Button
                size="small"
                color="error"
                onClick={() => act(() => api.post(`/api/invoices/${invoice.id}/cancel`))}
              >
                Cancel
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
        title="Invoices"
        subtitle="Billing, payments and PDF delivery"
        action={
          isStaff && (
            <Button variant="contained" onClick={() => setGenOpen(true)}>
              Generate from work order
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

      {genOpen && (
        <GenerateDialog
          onClose={() => setGenOpen(false)}
          onDone={() => {
            setGenOpen(false);
            reload();
          }}
        />
      )}

      {paying && (
        <RecordPaymentDialog
          invoice={paying}
          onClose={() => setPaying(null)}
          onDone={() => {
            setPaying(null);
            reload();
          }}
        />
      )}

      {viewing && (
        <InvoiceDetailDialog
          invoice={viewing}
          canVoid={isAdmin}
          canUpload={isStaff}
          onClose={() => setViewing(null)}
          onChanged={reload}
        />
      )}
    </>
  );
}

function GenerateDialog({ onClose, onDone }: { onClose: () => void; onDone: () => void }) {
  const [workOrderId, setWorkOrderId] = useState('');
  const [taxRate, setTaxRate] = useState('0');
  const [dueDate, setDueDate] = useState('');
  const [err, setErr] = useState<string | null>(null);

  const save = async () => {
    setErr(null);
    try {
      await api.post('/api/invoices/generate', {
        workOrderId: Number(workOrderId),
        taxRate: taxRate ? Number(taxRate) : 0,
        dueDate: dueDate || null,
      });
      onDone();
    } catch (e) {
      setErr(errorMessage(e));
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <DialogTitle>Generate invoice</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <TextField label="Work order id" type="number" value={workOrderId} onChange={(e) => setWorkOrderId(e.target.value)} />
          <TextField label="Tax rate %" type="number" value={taxRate} onChange={(e) => setTaxRate(e.target.value)} />
          <TextField label="Due date" type="date" InputLabelProps={{ shrink: true }} value={dueDate} onChange={(e) => setDueDate(e.target.value)} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={save}>
          Generate
        </Button>
      </DialogActions>
    </Dialog>
  );
}

function RecordPaymentDialog({
  invoice,
  onClose,
  onDone,
}: {
  invoice: Invoice;
  onClose: () => void;
  onDone: () => void;
}) {
  // Defaults to settling the whole balance, which is the common case.
  const [amount, setAmount] = useState(String(invoice.balance));
  const [method, setMethod] = useState<PaymentMethod>('CASH');
  const [reference, setReference] = useState('');
  const [note, setNote] = useState('');
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async () => {
    setBusy(true);
    setErr(null);
    try {
      await api.post(`/api/invoices/${invoice.id}/payments`, {
        amount: amount ? Number(amount) : null,
        method,
        reference: reference || null,
        note: note || null,
      });
      onDone();
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="xs" fullWidth>
      <DialogTitle>Record payment — invoice #{invoice.id}</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <Typography variant="body2" color="text.secondary">
            Total {money(invoice.total)} · already paid {money(invoice.amountPaid)} · outstanding{' '}
            {money(invoice.balance)}
          </Typography>
          <TextField
            label="Amount"
            type="number"
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            helperText="Leave blank to settle the full balance"
          />
          <TextField
            select
            label="Method"
            value={method}
            onChange={(e) => setMethod(e.target.value as PaymentMethod)}
          >
            {METHODS.map((m) => (
              <MenuItem key={m} value={m}>
                {m.replace(/_/g, ' ')}
              </MenuItem>
            ))}
          </TextField>
          <TextField label="Reference" value={reference} onChange={(e) => setReference(e.target.value)} />
          <TextField label="Note" value={note} onChange={(e) => setNote(e.target.value)} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={submit} disabled={busy}>
          Record payment
        </Button>
      </DialogActions>
    </Dialog>
  );
}

function InvoiceDetailDialog({
  invoice,
  canVoid,
  canUpload,
  onClose,
  onChanged,
}: {
  invoice: Invoice;
  canVoid: boolean;
  canUpload: boolean;
  onClose: () => void;
  onChanged: () => void;
}) {
  const { data, loading, error, reload } = useFetch<Payment[]>(
    () => api.get(`/api/invoices/${invoice.id}/payments`).then((r) => r.data),
    [invoice.id],
  );

  const voidPayment = async (paymentId: number) => {
    if (!window.confirm('Void this payment? The invoice balance will be restored.')) return;
    try {
      await api.delete(`/api/invoices/${invoice.id}/payments/${paymentId}`);
      reload();
      onChanged();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>Invoice #{invoice.id}</DialogTitle>
      <DialogContent>
        {error && <ErrorAlert error={error} />}
        <Stack spacing={3} sx={{ mt: 1 }}>
          <Typography variant="body2" color="text.secondary">
            Total {money(invoice.total)} · paid {money(invoice.amountPaid)} · balance{' '}
            {money(invoice.balance)}
          </Typography>

          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Received</TableCell>
                <TableCell>Method</TableCell>
                <TableCell>Reference</TableCell>
                <TableCell>Taken by</TableCell>
                <TableCell align="right">Amount</TableCell>
                {canVoid && <TableCell />}
              </TableRow>
            </TableHead>
            <TableBody>
              {(data ?? []).map((payment) => (
                <TableRow key={payment.id}>
                  <TableCell>{dateTime(payment.receivedAt)}</TableCell>
                  <TableCell>{payment.method.replace(/_/g, ' ')}</TableCell>
                  <TableCell>{payment.reference ?? '—'}</TableCell>
                  <TableCell>{payment.receivedByUsername ?? '—'}</TableCell>
                  <TableCell align="right">{money(payment.amount)}</TableCell>
                  {canVoid && (
                    <TableCell align="right">
                      <IconButton size="small" color="error" onClick={() => voidPayment(payment.id)}>
                        <DeleteIcon fontSize="small" />
                      </IconButton>
                    </TableCell>
                  )}
                </TableRow>
              ))}
              {!loading && (data ?? []).length === 0 && (
                <TableRow>
                  <TableCell colSpan={canVoid ? 6 : 5}>
                    <Typography variant="body2" color="text.secondary">
                      No payments recorded yet.
                    </Typography>
                  </TableCell>
                </TableRow>
              )}
            </TableBody>
          </Table>

          <AttachmentsPanel
            ownerType="INVOICE"
            ownerId={invoice.id}
            canUpload={canUpload}
            title="Proof of payment and other documents"
          />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
      </DialogActions>
    </Dialog>
  );
}
