import { useState } from 'react';
import {
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Stack,
  TextField,
  Tooltip,
} from '@mui/material';
import SwapVertIcon from '@mui/icons-material/SwapVert';
import { api, errorMessage } from '../api/client';
import { crud } from '../api/resource';
import CrudPage from '../components/CrudPage';
import StatusChip from '../components/StatusChip';
import { useAuth } from '../auth/AuthContext';
import { useFetch } from '../hooks/useFetch';
import { money } from '../format';
import type { SparePart, Supplier } from '../types';

const resource = crud<SparePart>('/api/spare-parts');

export default function SparePartsPage() {
  const { hasRole } = useAuth();
  const canManage = hasRole('ADMIN', 'MANAGER');

  // Only staff may read the supplier list, so mechanics simply get no options.
  const { data: suppliers } = useFetch<Supplier[]>(
    () =>
      canManage
        ? api.get('/api/suppliers', { params: { activeOnly: true } }).then((r) => r.data)
        : Promise.resolve([]),
    [canManage],
  );

  const supplierName = (id: unknown) =>
    (suppliers ?? []).find((s) => s.id === id)?.name ?? '—';

  return (
    <CrudPage
      title="Spare Parts"
      subtitle="Inventory with auditable stock movements"
      canWrite={canManage}
      fetchAll={() => api.get('/api/spare-parts').then((r) => r.data)}
      create={canManage ? resource.create : undefined}
      update={canManage ? resource.update : undefined}
      remove={hasRole('ADMIN') ? resource.remove : undefined}
      rowActions={(row, reload) => <StockButton part={row as unknown as SparePart} reload={reload} />}
      fields={[
        { name: 'partNumber', label: 'Part #', width: 130, required: true },
        { name: 'name', label: 'Name', required: true },
        { name: 'category', label: 'Category', width: 120 },
        { name: 'quantityInStock', label: 'In stock', type: 'number', width: 100, inForm: false },
        { name: 'reorderLevel', label: 'Reorder at', type: 'number', width: 110 },
        { name: 'unitPrice', label: 'Unit price', type: 'number', width: 110, format: (v) => <>{money(v as number)}</> },
        {
          name: 'belowReorder',
          label: 'Stock',
          width: 110,
          inForm: false,
          format: (v) => <StatusChip value={v ? 'WARNING' : 'OPERATIONAL'} />,
        },
        { name: 'location', label: 'Bin', width: 100 },
        {
          name: 'preferredSupplierId',
          label: 'Supplier',
          type: 'select',
          width: 150,
          options: (suppliers ?? []).map((s) => ({ label: s.name, value: s.id })),
          format: (v) => <>{supplierName(v)}</>,
        },
        { name: 'warrantyMonths', label: 'Warranty (months)', type: 'number', width: 150 },
        { name: 'description', label: 'Description', type: 'multiline', inTable: false },
      ]}
    />
  );
}

function StockButton({ part, reload }: { part: SparePart; reload: () => void }) {
  const [open, setOpen] = useState(false);
  const [type, setType] = useState('RECEIVE');
  const [quantity, setQuantity] = useState('1');
  const [reason, setReason] = useState('');
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async () => {
    setBusy(true);
    setErr(null);
    try {
      await api.post(`/api/spare-parts/${part.id}/stock`, {
        type,
        quantity: Number(quantity),
        reason: reason || null,
      });
      setOpen(false);
      reload();
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <Tooltip title="Stock movement">
        <Button size="small" startIcon={<SwapVertIcon />} onClick={() => setOpen(true)}>
          Stock
        </Button>
      </Tooltip>
      <Dialog open={open} onClose={() => setOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle>Stock movement — {part.name}</DialogTitle>
        <DialogContent>
          {err && <div style={{ color: '#c62828', marginBottom: 8 }}>{err}</div>}
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField select label="Type" value={type} onChange={(e) => setType(e.target.value)}>
              <MenuItem value="RECEIVE">Receive (add)</MenuItem>
              <MenuItem value="ISSUE">Issue (remove)</MenuItem>
              <MenuItem value="ADJUST">Adjust (signed delta)</MenuItem>
            </TextField>
            <TextField
              label="Quantity"
              type="number"
              value={quantity}
              onChange={(e) => setQuantity(e.target.value)}
              helperText="For ADJUST, a negative value reduces stock."
            />
            <TextField label="Reason" value={reason} onChange={(e) => setReason(e.target.value)} />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setOpen(false)}>Cancel</Button>
          <Button variant="contained" onClick={submit} disabled={busy}>
            Apply
          </Button>
        </DialogActions>
      </Dialog>
    </>
  );
}
