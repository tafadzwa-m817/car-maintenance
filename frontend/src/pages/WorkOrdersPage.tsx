import { useEffect, useState } from 'react';
import {
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  Grid,
  IconButton,
  MenuItem,
  Chip,
  Stack,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import AddIcon from '@mui/icons-material/Add';
import VisibilityIcon from '@mui/icons-material/Visibility';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { useAuth } from '../auth/AuthContext';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import AttachmentsPanel from '../components/AttachmentsPanel';
import JobCardPanel from '../components/JobCardPanel';
import TimeClockPanel from '../components/TimeClockPanel';
import QrCodeIcon from '@mui/icons-material/QrCode2';
import { openProtectedFile } from '../api/client';
import { dateOnly, dateTime, money } from '../format';
import type { Vehicle, Equipment, SparePart, UserResponse, WorkOrder } from '../types';

const PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];
const TYPES = ['CORRECTIVE', 'PREVENTIVE', 'INSPECTION'];
const STATUSES = ['REQUESTED', 'ASSIGNED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'];

export default function WorkOrdersPage() {
  const { hasRole } = useAuth();
  const isStaff = hasRole('ADMIN', 'MANAGER');
  const isMechanic = hasRole('MECHANIC');

  const { data, loading, error, reload } = useFetch<WorkOrder[]>(
    () => api.get('/api/jobs').then((r) => r.data),
    [],
  );

  const [createOpen, setCreateOpen] = useState(false);
  const [detail, setDetail] = useState<WorkOrder | null>(null);

  const columns: GridColDef[] = [
    { field: 'id', headerName: 'ID', width: 70 },
    { field: 'assetLabel', headerName: 'Asset', flex: 1, minWidth: 180 },
    { field: 'description', headerName: 'Description', flex: 1.4, minWidth: 200 },
    {
      field: 'status',
      headerName: 'Status',
      width: 130,
      renderCell: (p) => <StatusChip value={p.value as string} />,
    },
    {
      field: 'priority',
      headerName: 'Priority',
      width: 110,
      renderCell: (p) => <StatusChip value={p.value as string} />,
    },
    { field: 'type', headerName: 'Type', width: 120 },
    { field: 'mechanicName', headerName: 'Mechanic', width: 150 },
    {
      field: 'dueDate',
      headerName: 'Due',
      width: 110,
      renderCell: (p) => <>{dateOnly(p.value as string)}</>,
    },
    {
      field: 'onTime',
      headerName: 'SLA',
      width: 100,
      sortable: false,
      // Null until the job is completed, and only meaningful with a due date.
      renderCell: (p) =>
        p.value == null ? (
          <>—</>
        ) : (
          <Chip size="small" color={p.value ? 'success' : 'error'} label={p.value ? 'On time' : 'Late'} />
        ),
    },
    {
      field: 'underLabourWarranty',
      headerName: 'Warranty',
      width: 110,
      sortable: false,
      renderCell: (p) =>
        p.value ? <Chip size="small" color="info" label="In warranty" /> : <>—</>,
    },
    {
      field: '__actions',
      headerName: '',
      width: 60,
      sortable: false,
      renderCell: (p) => (
        <Tooltip title="Open">
          <IconButton size="small" onClick={() => setDetail(p.row as WorkOrder)}>
            <VisibilityIcon fontSize="small" />
          </IconButton>
        </Tooltip>
      ),
    },
  ];

  return (
    <>
      <PageHeader
        title="Work Orders"
        subtitle="Maintenance jobs across the fleet"
        action={
          <Button variant="contained" startIcon={<AddIcon />} onClick={() => setCreateOpen(true)}>
            New work order
          </Button>
        }
      />
      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : (
        <DataGrid
          autoHeight
          rows={data ?? []}
          columns={columns}
          pageSizeOptions={[10, 25, 50]}
          initialState={{ pagination: { paginationModel: { pageSize: 10 } } }}
          disableRowSelectionOnClick
        />
      )}

      {createOpen && (
        <CreateWorkOrderDialog
          isStaff={isStaff}
          onClose={() => setCreateOpen(false)}
          onCreated={() => {
            setCreateOpen(false);
            reload();
          }}
        />
      )}

      {detail && (
        <WorkOrderDetailDialog
          workOrder={detail}
          isStaff={isStaff}
          isMechanic={isMechanic}
          onClose={() => setDetail(null)}
          onChanged={(updated) => {
            setDetail(updated);
            reload();
          }}
        />
      )}
    </>
  );
}

function CreateWorkOrderDialog({
  isStaff,
  onClose,
  onCreated,
}: {
  isStaff: boolean;
  onClose: () => void;
  onCreated: () => void;
}) {
  const [assetKind, setAssetKind] = useState<'VEHICLE' | 'EQUIPMENT'>('VEHICLE');
  const [vehicleId, setVehicleId] = useState<number | ''>('');
  const [equipmentId, setEquipmentId] = useState<number | ''>('');
  const [description, setDescription] = useState('');
  const [priority, setPriority] = useState('MEDIUM');
  const [type, setType] = useState('CORRECTIVE');
  const [dueDate, setDueDate] = useState('');
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const [vehicles, setVehicles] = useState<Vehicle[]>([]);
  const [equipment, setEquipment] = useState<Equipment[]>([]);

  useEffect(() => {
    api.get<Vehicle[]>('/api/vehicles').then((r) => setVehicles(r.data)).catch(() => undefined);
    if (isStaff) {
      api.get<Equipment[]>('/api/equipment').then((r) => setEquipment(r.data)).catch(() => undefined);
    }
  }, [isStaff]);

  const submit = async () => {
    setBusy(true);
    setErr(null);
    try {
      await api.post('/api/jobs', {
        vehicleId: assetKind === 'VEHICLE' ? vehicleId || null : null,
        equipmentId: assetKind === 'EQUIPMENT' ? equipmentId || null : null,
        description,
        priority,
        type,
        dueDate: dueDate || null,
      });
      onCreated();
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>New work order</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          {isStaff && (
            <TextField
              select
              label="Asset type"
              value={assetKind}
              onChange={(e) => setAssetKind(e.target.value as 'VEHICLE' | 'EQUIPMENT')}
            >
              <MenuItem value="VEHICLE">Vehicle</MenuItem>
              <MenuItem value="EQUIPMENT">Equipment</MenuItem>
            </TextField>
          )}
          {assetKind === 'VEHICLE' ? (
            <TextField
              select
              label="Vehicle"
              value={vehicleId}
              onChange={(e) => setVehicleId(Number(e.target.value))}
              required
            >
              {vehicles.map((v) => (
                <MenuItem key={v.id} value={v.id}>
                  {v.year} {v.make} {v.model} ({v.licensePlate})
                </MenuItem>
              ))}
            </TextField>
          ) : (
            <TextField
              select
              label="Equipment"
              value={equipmentId}
              onChange={(e) => setEquipmentId(Number(e.target.value))}
              required
            >
              {equipment.map((eq) => (
                <MenuItem key={eq.id} value={eq.id}>
                  {eq.name}
                </MenuItem>
              ))}
            </TextField>
          )}
          <TextField
            label="Description"
            multiline
            minRows={3}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            required
          />
          <TextField select label="Priority" value={priority} onChange={(e) => setPriority(e.target.value)}>
            {PRIORITIES.map((p) => (
              <MenuItem key={p} value={p}>
                {p}
              </MenuItem>
            ))}
          </TextField>
          <TextField select label="Type" value={type} onChange={(e) => setType(e.target.value)}>
            {TYPES.map((t) => (
              <MenuItem key={t} value={t}>
                {t}
              </MenuItem>
            ))}
          </TextField>
          <TextField
            label="Due date"
            type="date"
            InputLabelProps={{ shrink: true }}
            value={dueDate}
            onChange={(e) => setDueDate(e.target.value)}
          />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={submit} disabled={busy}>
          {busy ? 'Creating…' : 'Create'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}

function WorkOrderDetailDialog({
  workOrder,
  isStaff,
  isMechanic,
  onClose,
  onChanged,
}: {
  workOrder: WorkOrder;
  isStaff: boolean;
  isMechanic: boolean;
  onClose: () => void;
  onChanged: (updated: WorkOrder) => void;
}) {
  const [wo, setWo] = useState<WorkOrder>(workOrder);
  const [mechanics, setMechanics] = useState<UserResponse[]>([]);
  const [parts, setParts] = useState<SparePart[]>([]);
  const [mechanicId, setMechanicId] = useState<number | ''>(workOrder.mechanicId ?? '');
  const [status, setStatus] = useState(workOrder.status);
  const [workNotes, setWorkNotes] = useState(workOrder.workNotes ?? '');
  const [laborHours, setLaborHours] = useState<string>(workOrder.laborHours?.toString() ?? '');
  const [cost, setCost] = useState<string>(workOrder.cost?.toString() ?? '');
  const [partId, setPartId] = useState<number | ''>('');
  const [partQty, setPartQty] = useState('1');
  const [err, setErr] = useState<string | null>(null);

  useEffect(() => {
    if (isStaff) {
      api.get<UserResponse[]>('/api/users/mechanics').then((r) => setMechanics(r.data)).catch(() => undefined);
    }
    if (isStaff || isMechanic) {
      api.get<SparePart[]>('/api/spare-parts').then((r) => setParts(r.data)).catch(() => undefined);
    }
  }, [isStaff, isMechanic]);

  const refresh = async () => {
    const { data } = await api.get<WorkOrder>(`/api/jobs/${wo.id}`);
    setWo(data);
    onChanged(data);
  };

  const run = async (fn: () => Promise<unknown>) => {
    setErr(null);
    try {
      await fn();
      await refresh();
    } catch (e) {
      setErr(errorMessage(e));
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="md" fullWidth>
      <DialogTitle>
        Work order #{wo.id} — <StatusChip value={wo.status} />
      </DialogTitle>
      <DialogContent dividers>
        {err && <ErrorAlert error={err} />}
        <Grid container spacing={2}>
          <Grid item xs={12} md={6}>
            <Typography variant="subtitle2">Asset</Typography>
            <Typography gutterBottom>{wo.assetLabel}</Typography>
            <Typography variant="subtitle2">Description</Typography>
            <Typography gutterBottom>{wo.description}</Typography>
            <Typography variant="subtitle2">Priority / Type</Typography>
            <Typography gutterBottom>
              {wo.priority} / {wo.type}
            </Typography>
            <Typography variant="subtitle2">Mechanic</Typography>
            <Typography gutterBottom>{wo.mechanicName ?? '—'}</Typography>
            <Typography variant="subtitle2">Parts cost</Typography>
            <Typography gutterBottom>{money(wo.partsCost)}</Typography>

            <Typography variant="subtitle2">Measured labour</Typography>
            <Typography gutterBottom>
              {wo.clockedHours != null ? `${wo.clockedHours.toFixed(2)}h clocked` : '—'}
              {wo.laborHours != null && ` · ${wo.laborHours}h billed`}
            </Typography>

            <Typography variant="subtitle2">Completed</Typography>
            <Typography gutterBottom>
              {wo.completedAt ? dateTime(wo.completedAt) : 'Not yet'}
              {wo.turnaroundHours != null && ` · ${wo.turnaroundHours.toFixed(1)}h turnaround`}
              {wo.onTime != null && (wo.onTime ? ' · on time' : ' · late')}
            </Typography>

            <Typography variant="subtitle2">Labour warranty</Typography>
            <Typography>
              {wo.warrantyUntilDate
                ? `Until ${dateOnly(wo.warrantyUntilDate)}${
                    wo.warrantyUntilMileage != null
                      ? ` or ${wo.warrantyUntilMileage.toLocaleString()} km`
                      : ''
                  }`
                : 'Starts when the job is completed'}
            </Typography>
          </Grid>

          <Grid item xs={12} md={6}>
            {isStaff && (
              <Box sx={{ mb: 2 }}>
                <Typography variant="subtitle2" gutterBottom>
                  Assign mechanic
                </Typography>
                <Stack direction="row" spacing={1}>
                  <TextField
                    select
                    size="small"
                    fullWidth
                    value={mechanicId}
                    onChange={(e) => setMechanicId(Number(e.target.value))}
                  >
                    {mechanics.map((m) => (
                      <MenuItem key={m.id} value={m.id}>
                        {m.fullName}
                      </MenuItem>
                    ))}
                  </TextField>
                  <Button
                    variant="outlined"
                    disabled={!mechanicId}
                    onClick={() => run(() => api.put(`/api/jobs/${wo.id}/assign`, { mechanicId }))}
                  >
                    Assign
                  </Button>
                </Stack>
              </Box>
            )}

            <Typography variant="subtitle2" gutterBottom>
              Update status
            </Typography>
            <Stack spacing={1}>
              <TextField
                select
                size="small"
                value={status}
                onChange={(e) => setStatus(e.target.value as WorkOrder['status'])}
              >
                {STATUSES.map((s) => (
                  <MenuItem key={s} value={s}>
                    {s}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                size="small"
                label="Work notes"
                multiline
                minRows={2}
                value={workNotes}
                onChange={(e) => setWorkNotes(e.target.value)}
              />
              <Stack direction="row" spacing={1}>
                <TextField
                  size="small"
                  label="Labour hours"
                  type="number"
                  value={laborHours}
                  onChange={(e) => setLaborHours(e.target.value)}
                />
                <TextField
                  size="small"
                  label="Cost"
                  type="number"
                  value={cost}
                  onChange={(e) => setCost(e.target.value)}
                />
              </Stack>
              <Button
                variant="outlined"
                onClick={() =>
                  run(() =>
                    api.put(`/api/jobs/${wo.id}/status`, {
                      status,
                      workNotes: workNotes || null,
                      laborHours: laborHours ? Number(laborHours) : null,
                      cost: cost ? Number(cost) : null,
                    }),
                  )
                }
              >
                Save status
              </Button>
            </Stack>

            {(isStaff || isMechanic) && (
              <Box sx={{ mt: 2 }}>
                <Typography variant="subtitle2" gutterBottom>
                  Add part
                </Typography>
                <Stack direction="row" spacing={1}>
                  <TextField
                    select
                    size="small"
                    fullWidth
                    value={partId}
                    onChange={(e) => setPartId(Number(e.target.value))}
                  >
                    {parts.map((p) => (
                      <MenuItem key={p.id} value={p.id}>
                        {p.name} ({p.quantityInStock} in stock)
                      </MenuItem>
                    ))}
                  </TextField>
                  <TextField
                    size="small"
                    type="number"
                    label="Qty"
                    sx={{ width: 90 }}
                    value={partQty}
                    onChange={(e) => setPartQty(e.target.value)}
                  />
                  <Button
                    variant="outlined"
                    disabled={!partId}
                    onClick={() =>
                      run(() =>
                        api.post(`/api/jobs/${wo.id}/parts`, {
                          sparePartId: partId,
                          quantity: Number(partQty),
                        }),
                      )
                    }
                  >
                    Add
                  </Button>
                </Stack>
              </Box>
            )}
          </Grid>

          <Grid item xs={12}>
            <Divider sx={{ my: 1 }} />
            <Typography variant="subtitle2" gutterBottom>
              Parts used
            </Typography>
            {wo.parts.length === 0 ? (
              <Typography color="text.secondary">None</Typography>
            ) : (
              wo.parts.map((p, i) => (
                <Stack key={i} direction="row" spacing={1} alignItems="center">
                  <Typography variant="body2">
                    {p.quantity} × {p.partName} — {money(p.lineTotal)}
                  </Typography>
                  {p.warrantyUntil && (
                    <Chip
                      size="small"
                      variant="outlined"
                      color={p.underWarranty ? 'info' : 'default'}
                      label={`warranty to ${dateOnly(p.warrantyUntil)}`}
                    />
                  )}
                </Stack>
              ))
            )}
          </Grid>

          <Grid item xs={12}>
            <Divider sx={{ my: 1 }} />
            <TimeClockPanel workOrderId={wo.id} />
          </Grid>

          <Grid item xs={12}>
            <JobCardPanel workOrderId={wo.id} />
          </Grid>

          <Grid item xs={12}>
            <AttachmentsPanel
              ownerType="WORK_ORDER"
              ownerId={wo.id}
              title="Photos and documents"
            />
          </Grid>
        </Grid>
      </DialogContent>
      <DialogActions>
        <Button
          startIcon={<QrCodeIcon />}
          onClick={() => openProtectedFile(`/api/labels/work-orders/${wo.id}.png?size=512`)}
        >
          Job card QR
        </Button>
        <Button onClick={onClose}>Close</Button>
      </DialogActions>
    </Dialog>
  );
}
