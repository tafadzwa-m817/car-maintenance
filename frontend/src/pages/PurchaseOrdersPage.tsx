import { useState } from 'react';
import {
  Box,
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
  Typography,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import AddIcon from '@mui/icons-material/Add';
import DeleteIcon from '@mui/icons-material/Delete';
import SendIcon from '@mui/icons-material/Send';
import InventoryIcon from '@mui/icons-material/Inventory';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import { dateOnly, money } from '../format';
import type { PurchaseOrder, SparePart, Supplier } from '../types';

interface DraftLine {
  sparePartId: number | '';
  quantity: number;
  unitCost: number;
}

export default function PurchaseOrdersPage() {
  const { data, loading, error, reload } = useFetch<PurchaseOrder[]>(
    () => api.get('/api/purchase-orders').then((r) => r.data),
    [],
  );
  const { data: suppliers } = useFetch<Supplier[]>(
    () => api.get('/api/suppliers', { params: { activeOnly: true } }).then((r) => r.data),
    [],
  );

  const [createOpen, setCreateOpen] = useState(false);
  const [receiving, setReceiving] = useState<PurchaseOrder | null>(null);

  const act = async (fn: () => Promise<unknown>) => {
    try {
      await fn();
      reload();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const columns: GridColDef[] = [
    { field: 'reference', headerName: 'Reference', width: 130 },
    { field: 'supplierName', headerName: 'Supplier', flex: 1, minWidth: 160 },
    {
      field: 'status',
      headerName: 'Status',
      width: 170,
      renderCell: (p) => <StatusChip value={p.value as string} />,
    },
    {
      field: 'lines',
      headerName: 'Lines',
      width: 80,
      valueGetter: (_value, row) => (row as PurchaseOrder).lines.length,
    },
    {
      field: 'total',
      headerName: 'Total',
      width: 120,
      renderCell: (p) => <>{money(p.value as number)}</>,
    },
    {
      field: 'expectedDate',
      headerName: 'Expected',
      width: 120,
      renderCell: (p) => <>{dateOnly(p.value as string)}</>,
    },
    {
      field: '__actions',
      headerName: 'Actions',
      width: 250,
      sortable: false,
      renderCell: (p) => {
        const po = p.row as PurchaseOrder;
        return (
          <Stack direction="row" spacing={0.5}>
            {po.status === 'DRAFT' && (
              <Button
                size="small"
                startIcon={<SendIcon />}
                onClick={() => act(() => api.post(`/api/purchase-orders/${po.id}/send`))}
              >
                Send
              </Button>
            )}
            {(po.status === 'SENT' || po.status === 'PARTIALLY_RECEIVED') && (
              <Button size="small" startIcon={<InventoryIcon />} onClick={() => setReceiving(po)}>
                Receive
              </Button>
            )}
            {(po.status === 'DRAFT' || po.status === 'SENT') && (
              <Button
                size="small"
                color="error"
                onClick={() => act(() => api.post(`/api/purchase-orders/${po.id}/cancel`))}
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
        title="Purchase Orders"
        subtitle="Order stock from suppliers; receiving posts it into inventory"
        action={
          <Stack direction="row" spacing={1}>
            <Button variant="outlined" onClick={() => setCreateOpen(true)}>
              New order
            </Button>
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
            rows={data ?? []}
            columns={columns}
            pageSizeOptions={[10, 25, 50]}
            initialState={{ pagination: { paginationModel: { pageSize: 10 } } }}
            disableRowSelectionOnClick
          />
        </Card>
      )}

      {createOpen && (
        <CreateOrderDialog
          suppliers={suppliers ?? []}
          onClose={() => setCreateOpen(false)}
          onDone={() => {
            setCreateOpen(false);
            reload();
          }}
        />
      )}

      {receiving && (
        <ReceiveDialog
          order={receiving}
          onClose={() => setReceiving(null)}
          onDone={() => {
            setReceiving(null);
            reload();
          }}
        />
      )}
    </>
  );
}

function CreateOrderDialog({
  suppliers,
  onClose,
  onDone,
}: {
  suppliers: Supplier[];
  onClose: () => void;
  onDone: () => void;
}) {
  const { data: parts } = useFetch<SparePart[]>(
    () => api.get('/api/spare-parts').then((r) => r.data),
    [],
  );

  const [supplierId, setSupplierId] = useState<number | ''>('');
  const [expectedDate, setExpectedDate] = useState('');
  const [notes, setNotes] = useState('');
  const [lines, setLines] = useState<DraftLine[]>([{ sparePartId: '', quantity: 1, unitCost: 0 }]);
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const setLine = (index: number, patch: Partial<DraftLine>) =>
    setLines((cur) => cur.map((l, i) => (i === index ? { ...l, ...patch } : l)));

  const submit = async () => {
    setBusy(true);
    setErr(null);
    try {
      await api.post('/api/purchase-orders', {
        supplierId: Number(supplierId),
        expectedDate: expectedDate || null,
        notes: notes || null,
        lines: lines
          .filter((l) => l.sparePartId !== '')
          .map((l) => ({
            sparePartId: Number(l.sparePartId),
            quantity: Number(l.quantity),
            unitCost: Number(l.unitCost),
          })),
      });
      onDone();
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  /** Drafts an order covering everything this supplier stocks that is running low. */
  const fromReorderList = async () => {
    setBusy(true);
    setErr(null);
    try {
      await api.post('/api/purchase-orders/from-reorder', null, {
        params: { supplierId: Number(supplierId), expectedDate: expectedDate || undefined },
      });
      onDone();
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>New purchase order</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <Stack direction="row" spacing={2}>
            <TextField
              select
              label="Supplier"
              fullWidth
              required
              value={supplierId}
              onChange={(e) => setSupplierId(Number(e.target.value))}
            >
              {suppliers.map((s) => (
                <MenuItem key={s.id} value={s.id}>
                  {s.name}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              label="Expected date"
              type="date"
              InputLabelProps={{ shrink: true }}
              value={expectedDate}
              onChange={(e) => setExpectedDate(e.target.value)}
            />
          </Stack>

          <Button disabled={!supplierId || busy} onClick={fromReorderList}>
            Fill from the reorder list
          </Button>

          <Typography variant="subtitle2">Lines</Typography>
          {lines.map((line, i) => (
            <Stack key={i} direction="row" spacing={1} alignItems="center">
              <TextField
                select
                label="Part"
                fullWidth
                value={line.sparePartId}
                onChange={(e) => {
                  const id = Number(e.target.value);
                  const part = (parts ?? []).find((p) => p.id === id);
                  setLine(i, { sparePartId: id, unitCost: part?.unitPrice ?? 0 });
                }}
              >
                {(parts ?? []).map((p) => (
                  <MenuItem key={p.id} value={p.id}>
                    {p.partNumber} — {p.name} (in stock: {p.quantityInStock})
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                label="Qty"
                type="number"
                sx={{ width: 100 }}
                value={line.quantity}
                onChange={(e) => setLine(i, { quantity: Number(e.target.value) })}
              />
              <TextField
                label="Unit cost"
                type="number"
                sx={{ width: 130 }}
                value={line.unitCost}
                onChange={(e) => setLine(i, { unitCost: Number(e.target.value) })}
              />
              <IconButton
                color="error"
                onClick={() => setLines((cur) => cur.filter((_, idx) => idx !== i))}
              >
                <DeleteIcon />
              </IconButton>
            </Stack>
          ))}
          <Button
            startIcon={<AddIcon />}
            onClick={() => setLines((cur) => [...cur, { sparePartId: '', quantity: 1, unitCost: 0 }])}
          >
            Add line
          </Button>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={submit} disabled={busy || !supplierId}>
          Create draft
        </Button>
      </DialogActions>
    </Dialog>
  );
}

function ReceiveDialog({
  order,
  onClose,
  onDone,
}: {
  order: PurchaseOrder;
  onClose: () => void;
  onDone: () => void;
}) {
  // Default to receiving everything still outstanding on each line.
  const [quantities, setQuantities] = useState<Record<number, number>>(
    Object.fromEntries(order.lines.map((l) => [l.id, l.quantityOutstanding])),
  );
  const [reference, setReference] = useState('');
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async () => {
    setBusy(true);
    setErr(null);
    try {
      await api.post(`/api/purchase-orders/${order.id}/receive`, {
        reference: reference || null,
        lines: order.lines
          .filter((l) => (quantities[l.id] ?? 0) > 0)
          .map((l) => ({ lineId: l.id, quantity: quantities[l.id] })),
      });
      onDone();
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>Receive goods — {order.reference}</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Box sx={{ mt: 1 }}>
          <TextField
            label="Goods-received note reference"
            fullWidth
            value={reference}
            onChange={(e) => setReference(e.target.value)}
            sx={{ mb: 2 }}
          />
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Part</TableCell>
                <TableCell align="right">Ordered</TableCell>
                <TableCell align="right">Already received</TableCell>
                <TableCell align="right">Outstanding</TableCell>
                <TableCell align="right">Receive now</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {order.lines.map((line) => (
                <TableRow key={line.id}>
                  <TableCell>
                    {line.partNumber} — {line.partName}
                  </TableCell>
                  <TableCell align="right">{line.quantityOrdered}</TableCell>
                  <TableCell align="right">{line.quantityReceived}</TableCell>
                  <TableCell align="right">{line.quantityOutstanding}</TableCell>
                  <TableCell align="right">
                    <TextField
                      type="number"
                      size="small"
                      sx={{ width: 100 }}
                      inputProps={{ min: 0, max: line.quantityOutstanding }}
                      value={quantities[line.id] ?? 0}
                      onChange={(e) =>
                        setQuantities((cur) => ({ ...cur, [line.id]: Number(e.target.value) }))
                      }
                    />
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </Box>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={submit} disabled={busy}>
          Receive into stock
        </Button>
      </DialogActions>
    </Dialog>
  );
}
