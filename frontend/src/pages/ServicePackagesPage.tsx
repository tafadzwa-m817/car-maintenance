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
  TextField,
  Typography,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import AddIcon from '@mui/icons-material/Add';
import DeleteIcon from '@mui/icons-material/Delete';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { useAuth } from '../auth/AuthContext';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import { money } from '../format';
import type { ServicePackage, SparePart } from '../types';

interface DraftItem {
  sparePartId: number | '';
  quantity: number;
}

/**
 * Named bundles of labour and parts. Quoting or setting up a job becomes one
 * choice rather than a list typed from memory.
 */
export default function ServicePackagesPage() {
  const { hasRole } = useAuth();
  const canManage = hasRole('ADMIN', 'MANAGER');

  const { data, loading, error, reload } = useFetch<ServicePackage[]>(
    () => api.get('/api/service-packages').then((r) => r.data),
    [],
  );

  const [editing, setEditing] = useState<ServicePackage | null>(null);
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
    { field: 'code', headerName: 'Code', width: 130 },
    { field: 'name', headerName: 'Name', flex: 1, minWidth: 180 },
    { field: 'appliesTo', headerName: 'Applies to', width: 170 },
    { field: 'labourHours', headerName: 'Labour (h)', width: 110 },
    {
      field: 'partsTotal',
      headerName: 'Parts',
      width: 110,
      renderCell: (p) => <>{money(p.value as number)}</>,
    },
    {
      field: 'indicativePrice',
      headerName: 'Indicative price',
      width: 150,
      renderCell: (p) => <>{money(p.value as number)}</>,
    },
    {
      field: 'active',
      headerName: 'Status',
      width: 110,
      renderCell: (p) => <StatusChip value={p.value ? 'OPERATIONAL' : 'RETIRED'} />,
    },
    ...(canManage
      ? [
          {
            field: '__actions',
            headerName: 'Actions',
            width: 220,
            sortable: false,
            renderCell: (p) => {
              const pkg = p.row as ServicePackage;
              return (
                <Stack direction="row" spacing={0.5}>
                  <Button size="small" onClick={() => setEditing(pkg)}>
                    Edit
                  </Button>
                  <Button
                    size="small"
                    onClick={() => {
                      const workOrderId = window.prompt('Apply to which work order id?');
                      if (!workOrderId) return;
                      act(() =>
                        api.post(`/api/service-packages/${pkg.id}/apply`, null, {
                          params: { workOrderId: Number(workOrderId) },
                        }),
                      );
                    }}
                  >
                    Apply
                  </Button>
                  <Button
                    size="small"
                    onClick={() => {
                      const customerUserId = window.prompt('Quote to which customer user id?');
                      if (!customerUserId) return;
                      act(() =>
                        api.post(`/api/service-packages/${pkg.id}/quote`, null, {
                          params: { customerUserId: Number(customerUserId) },
                        }),
                      );
                    }}
                  >
                    Quote
                  </Button>
                </Stack>
              );
            },
          } as GridColDef,
        ]
      : []),
  ];

  return (
    <>
      <PageHeader
        title="Service Packages"
        subtitle="Fixed bundles of labour and parts, priced consistently"
        action={
          canManage && (
            <Button variant="contained" startIcon={<AddIcon />} onClick={() => setCreating(true)}>
              New package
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

      {(creating || editing) && (
        <PackageDialog
          existing={editing}
          onClose={() => {
            setCreating(false);
            setEditing(null);
          }}
          onDone={() => {
            setCreating(false);
            setEditing(null);
            reload();
          }}
        />
      )}
    </>
  );
}

function PackageDialog({
  existing,
  onClose,
  onDone,
}: {
  existing: ServicePackage | null;
  onClose: () => void;
  onDone: () => void;
}) {
  const { data: parts } = useFetch<SparePart[]>(
    () => api.get('/api/spare-parts').then((r) => r.data),
    [],
  );

  const [code, setCode] = useState(existing?.code ?? '');
  const [name, setName] = useState(existing?.name ?? '');
  const [description, setDescription] = useState(existing?.description ?? '');
  const [labourHours, setLabourHours] = useState(String(existing?.labourHours ?? 1));
  const [fixedPrice, setFixedPrice] = useState(existing?.fixedPrice?.toString() ?? '');
  const [appliesTo, setAppliesTo] = useState(existing?.appliesTo ?? '');
  const [items, setItems] = useState<DraftItem[]>(
    existing?.items.map((i) => ({ sparePartId: i.sparePartId, quantity: i.quantity })) ?? [],
  );
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const save = async () => {
    setBusy(true);
    setErr(null);
    try {
      const payload = {
        code,
        name,
        description: description || null,
        labourHours: Number(labourHours),
        fixedPrice: fixedPrice ? Number(fixedPrice) : null,
        appliesTo: appliesTo || null,
        items: items
          .filter((i) => i.sparePartId !== '')
          .map((i) => ({ sparePartId: Number(i.sparePartId), quantity: Number(i.quantity) })),
      };
      if (existing) {
        await api.put(`/api/service-packages/${existing.id}`, payload);
      } else {
        await api.post('/api/service-packages', payload);
      }
      onDone();
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>{existing ? `Edit ${existing.code}` : 'New service package'}</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <Stack direction="row" spacing={2}>
            <TextField label="Code" sx={{ width: 180 }} value={code} onChange={(e) => setCode(e.target.value)} />
            <TextField label="Name" fullWidth value={name} onChange={(e) => setName(e.target.value)} />
          </Stack>
          <TextField
            label="Description"
            multiline
            minRows={2}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
          />
          <Stack direction="row" spacing={2}>
            <TextField
              label="Labour hours"
              type="number"
              value={labourHours}
              onChange={(e) => setLabourHours(e.target.value)}
            />
            <TextField
              label="Fixed price"
              type="number"
              helperText="Leave blank to price from labour + parts"
              value={fixedPrice}
              onChange={(e) => setFixedPrice(e.target.value)}
            />
            <TextField
              label="Applies to"
              fullWidth
              placeholder="Petrol, up to 2.0L"
              value={appliesTo}
              onChange={(e) => setAppliesTo(e.target.value)}
            />
          </Stack>

          <Typography variant="subtitle2">Parts in this package</Typography>
          {items.map((item, i) => (
            <Stack key={i} direction="row" spacing={1} alignItems="center">
              <TextField
                select
                label="Part"
                fullWidth
                value={item.sparePartId}
                onChange={(e) =>
                  setItems((cur) =>
                    cur.map((x, idx) => (idx === i ? { ...x, sparePartId: Number(e.target.value) } : x)),
                  )
                }
              >
                {(parts ?? []).map((p) => (
                  <MenuItem key={p.id} value={p.id}>
                    {p.partNumber} — {p.name}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                label="Qty"
                type="number"
                sx={{ width: 100 }}
                value={item.quantity}
                onChange={(e) =>
                  setItems((cur) =>
                    cur.map((x, idx) => (idx === i ? { ...x, quantity: Number(e.target.value) } : x)),
                  )
                }
              />
              <IconButton color="error" onClick={() => setItems((cur) => cur.filter((_, idx) => idx !== i))}>
                <DeleteIcon />
              </IconButton>
            </Stack>
          ))}
          <Button
            startIcon={<AddIcon />}
            onClick={() => setItems((cur) => [...cur, { sparePartId: '', quantity: 1 }])}
          >
            Add part
          </Button>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={save} disabled={busy || !code || !name}>
          Save
        </Button>
      </DialogActions>
    </Dialog>
  );
}
