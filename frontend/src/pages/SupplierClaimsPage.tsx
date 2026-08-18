import { useState } from 'react';
import {
  Button,
  Card,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Stack,
  TextField,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import AddIcon from '@mui/icons-material/Add';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import { dateOnly, money } from '../format';
import type { SparePart, Supplier, SupplierClaim } from '../types';

/**
 * When a part fails inside its warranty the workshop absorbs the rework; this is
 * how that cost is recovered from the vendor that supplied it.
 */
export default function SupplierClaimsPage() {
  const { data, loading, error, reload } = useFetch<SupplierClaim[]>(
    () => api.get('/api/supplier-claims').then((r) => r.data),
    [],
  );
  const [creating, setCreating] = useState(false);

  const act = async (fn: () => Promise<unknown>) => {
    try {
      await fn();
      reload();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const columns: GridColDef[] = [
    { field: 'reference', headerName: 'Reference', width: 120 },
    { field: 'supplierName', headerName: 'Supplier', flex: 1, minWidth: 150 },
    { field: 'partName', headerName: 'Part', flex: 1, minWidth: 150 },
    { field: 'quantity', headerName: 'Qty', width: 70 },
    {
      field: 'claimedAmount',
      headerName: 'Claimed',
      width: 110,
      renderCell: (p) => <>{money(p.value as number)}</>,
    },
    {
      field: 'creditedAmount',
      headerName: 'Credited',
      width: 110,
      renderCell: (p) => <>{p.value == null ? '—' : money(p.value as number)}</>,
    },
    {
      field: 'status',
      headerName: 'Status',
      width: 130,
      renderCell: (p) => <StatusChip value={p.value as string} />,
    },
    {
      field: 'partFittedOn',
      headerName: 'Fitted',
      width: 110,
      renderCell: (p) => <>{dateOnly(p.value as string)}</>,
    },
    {
      field: '__actions',
      headerName: 'Actions',
      width: 250,
      sortable: false,
      renderCell: (p) => {
        const claim = p.row as SupplierClaim;
        return (
          <Stack direction="row" spacing={0.5}>
            {claim.status === 'DRAFT' && (
              <Button
                size="small"
                onClick={() => act(() => api.post(`/api/supplier-claims/${claim.id}/submit`))}
              >
                Submit
              </Button>
            )}
            {claim.status === 'SUBMITTED' && (
              <>
                <Button
                  size="small"
                  color="success"
                  onClick={() => {
                    const amount = window.prompt('Amount credited?', String(claim.claimedAmount));
                    if (amount === null) return;
                    act(() =>
                      api.post(`/api/supplier-claims/${claim.id}/settle`, null, {
                        params: { outcome: 'CREDITED', creditedAmount: Number(amount) },
                      }),
                    );
                  }}
                >
                  Credited
                </Button>
                <Button
                  size="small"
                  color="error"
                  onClick={() =>
                    act(() =>
                      api.post(`/api/supplier-claims/${claim.id}/settle`, null, {
                        params: { outcome: 'REJECTED' },
                      }),
                    )
                  }
                >
                  Rejected
                </Button>
              </>
            )}
          </Stack>
        );
      },
    },
  ];

  return (
    <>
      <PageHeader
        title="Supplier Claims"
        subtitle="Recover the cost of parts that failed under warranty"
        action={
          <Button variant="contained" startIcon={<AddIcon />} onClick={() => setCreating(true)}>
            New claim
          </Button>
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

      {creating && (
        <ClaimDialog
          onClose={() => setCreating(false)}
          onDone={() => {
            setCreating(false);
            reload();
          }}
        />
      )}
    </>
  );
}

function ClaimDialog({ onClose, onDone }: { onClose: () => void; onDone: () => void }) {
  const { data: suppliers } = useFetch<Supplier[]>(
    () => api.get('/api/suppliers', { params: { activeOnly: true } }).then((r) => r.data),
    [],
  );
  const { data: parts } = useFetch<SparePart[]>(
    () => api.get('/api/spare-parts').then((r) => r.data),
    [],
  );

  const [supplierId, setSupplierId] = useState<number | ''>('');
  const [sparePartId, setSparePartId] = useState<number | ''>('');
  const [quantity, setQuantity] = useState('1');
  const [claimedAmount, setClaimedAmount] = useState('');
  const [originalWorkOrderId, setOriginalWorkOrderId] = useState('');
  const [reworkWorkOrderId, setReworkWorkOrderId] = useState('');
  const [partFittedOn, setPartFittedOn] = useState('');
  const [faultDescription, setFaultDescription] = useState('');
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async () => {
    setBusy(true);
    setErr(null);
    try {
      await api.post('/api/supplier-claims', {
        supplierId: Number(supplierId),
        sparePartId: Number(sparePartId),
        quantity: Number(quantity),
        claimedAmount: claimedAmount ? Number(claimedAmount) : null,
        originalWorkOrderId: originalWorkOrderId ? Number(originalWorkOrderId) : null,
        reworkWorkOrderId: reworkWorkOrderId ? Number(reworkWorkOrderId) : null,
        partFittedOn: partFittedOn || null,
        faultDescription,
      });
      onDone();
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>New warranty claim</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <TextField
            select
            label="Supplier"
            value={supplierId}
            onChange={(e) => setSupplierId(Number(e.target.value))}
          >
            {(suppliers ?? []).map((s) => (
              <MenuItem key={s.id} value={s.id}>
                {s.name}
              </MenuItem>
            ))}
          </TextField>
          <TextField
            select
            label="Part that failed"
            value={sparePartId}
            onChange={(e) => {
              const id = Number(e.target.value);
              setSparePartId(id);
              const part = (parts ?? []).find((p) => p.id === id);
              if (part) setClaimedAmount(String(part.unitPrice * Number(quantity || 1)));
            }}
          >
            {(parts ?? []).map((p) => (
              <MenuItem key={p.id} value={p.id}>
                {p.partNumber} — {p.name}
              </MenuItem>
            ))}
          </TextField>
          <Stack direction="row" spacing={2}>
            <TextField
              label="Quantity"
              type="number"
              sx={{ width: 120 }}
              value={quantity}
              onChange={(e) => setQuantity(e.target.value)}
            />
            <TextField
              label="Amount claimed"
              type="number"
              helperText="Defaults to what the parts cost"
              value={claimedAmount}
              onChange={(e) => setClaimedAmount(e.target.value)}
            />
            <TextField
              label="Fitted on"
              type="date"
              InputLabelProps={{ shrink: true }}
              value={partFittedOn}
              onChange={(e) => setPartFittedOn(e.target.value)}
            />
          </Stack>
          <Stack direction="row" spacing={2}>
            <TextField
              label="Original work order id"
              type="number"
              value={originalWorkOrderId}
              onChange={(e) => setOriginalWorkOrderId(e.target.value)}
            />
            <TextField
              label="Rework work order id"
              type="number"
              value={reworkWorkOrderId}
              onChange={(e) => setReworkWorkOrderId(e.target.value)}
            />
          </Stack>
          <TextField
            label="Fault reported"
            multiline
            minRows={3}
            value={faultDescription}
            onChange={(e) => setFaultDescription(e.target.value)}
          />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button
          variant="contained"
          onClick={submit}
          disabled={busy || !supplierId || !sparePartId || !faultDescription}
        >
          Create draft
        </Button>
      </DialogActions>
    </Dialog>
  );
}
