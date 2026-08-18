import { useState } from 'react';
import {
  Button,
  Card,
  CardContent,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Grid,
  LinearProgress,
  MenuItem,
  Stack,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import AddIcon from '@mui/icons-material/Add';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { useAuth } from '../auth/AuthContext';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import { dateOnly } from '../format';
import type { Appointment, CapacityDay, ServicePackage, UserResponse, Vehicle } from '../types';

function isoDate(offsetDays: number) {
  const d = new Date();
  d.setDate(d.getDate() + offsetDays);
  return d.toISOString().slice(0, 10);
}

export default function AppointmentsPage() {
  const { hasRole } = useAuth();
  const isStaff = hasRole('ADMIN', 'MANAGER');

  const { data, loading, error, reload } = useFetch<Appointment[]>(
    () => api.get('/api/appointments').then((r) => r.data),
    [],
  );
  const [booking, setBooking] = useState(false);

  const act = async (fn: () => Promise<unknown>) => {
    try {
      await fn();
      reload();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const columns: GridColDef[] = [
    { field: 'scheduledDate', headerName: 'Date', width: 120, renderCell: (p) => <>{dateOnly(p.value as string)}</> },
    { field: 'scheduledTime', headerName: 'Time', width: 90, renderCell: (p) => <>{(p.value as string) ?? '—'}</> },
    { field: 'customerName', headerName: 'Customer', width: 150 },
    { field: 'vehicleLabel', headerName: 'Vehicle', flex: 1, minWidth: 180 },
    { field: 'description', headerName: 'Requested work', flex: 1.2, minWidth: 180 },
    { field: 'durationMinutes', headerName: 'Mins', width: 80 },
    {
      field: 'status',
      headerName: 'Status',
      width: 130,
      renderCell: (p) => <StatusChip value={p.value as string} />,
    },
    { field: 'assignedTechnicianName', headerName: 'Technician', width: 150 },
    {
      field: 'workOrderId',
      headerName: 'WO',
      width: 80,
      renderCell: (p) => <>{p.value ? `#${p.value}` : '—'}</>,
    },
    {
      field: '__actions',
      headerName: 'Actions',
      width: 200,
      sortable: false,
      renderCell: (p) => {
        const appointment = p.row as Appointment;
        return (
          <Stack direction="row" spacing={0.5}>
            {isStaff && appointment.status === 'REQUESTED' && (
              <Tooltip title="Confirm and raise the work order">
                <Button
                  size="small"
                  color="success"
                  onClick={() => {
                    const technicianUserId = window.prompt('Assign to technician user id? (optional)');
                    act(() =>
                      api.post(`/api/appointments/${appointment.id}/confirm`, null, {
                        params: technicianUserId ? { technicianUserId: Number(technicianUserId) } : {},
                      }),
                    );
                  }}
                >
                  Confirm
                </Button>
              </Tooltip>
            )}
            {(appointment.status === 'REQUESTED' || appointment.status === 'CONFIRMED') && (
              <Button
                size="small"
                color="error"
                onClick={() => {
                  const reason = window.prompt('Reason for cancelling? (optional)');
                  if (reason === null) return;
                  act(() =>
                    api.post(`/api/appointments/${appointment.id}/cancel`, null, {
                      params: reason ? { reason } : {},
                    }),
                  );
                }}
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
        title="Bookings"
        subtitle={isStaff ? 'The diary, and the capacity behind it' : 'Your service bookings'}
        action={
          <Button variant="contained" startIcon={<AddIcon />} onClick={() => setBooking(true)}>
            Book a slot
          </Button>
        }
      />

      {isStaff && <CapacityBoard />}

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

      {booking && (
        <BookingDialog
          isStaff={isStaff}
          onClose={() => setBooking(false)}
          onDone={() => {
            setBooking(false);
            reload();
          }}
        />
      )}
    </>
  );
}

/** Technician time available against time already committed, day by day. */
function CapacityBoard() {
  const { data, loading } = useFetch<CapacityDay[]>(
    () =>
      api
        .get('/api/appointments/capacity', { params: { from: isoDate(0), to: isoDate(6) } })
        .then((r) => r.data),
    [],
  );

  if (loading || !data) return null;

  return (
    <Card sx={{ mb: 2 }}>
      <CardContent>
        <Typography variant="subtitle1" gutterBottom>
          Capacity — next seven days
        </Typography>
        <Grid container spacing={2}>
          {data.map((day) => {
            const used = day.capacityMinutes === 0
              ? 0
              : Math.min((day.bookedMinutes / day.capacityMinutes) * 100, 100);
            return (
              <Grid item xs={12} sm={6} md={12 / 7} key={day.date}>
                <Typography variant="caption" color="text.secondary">
                  {dateOnly(day.date)}
                </Typography>
                <LinearProgress
                  variant="determinate"
                  value={used}
                  color={day.overbooked ? 'error' : used > 80 ? 'warning' : 'primary'}
                  sx={{ height: 8, borderRadius: 1, my: 0.5 }}
                />
                <Typography variant="caption" display="block">
                  {Math.round(day.bookedMinutes / 60)}h of {Math.round(day.capacityMinutes / 60)}h
                  {day.overbooked ? ' — overbooked' : ''}
                </Typography>
                <Typography variant="caption" color="text.secondary">
                  {day.techniciansAvailable} tech · {day.appointmentCount} booked
                </Typography>
              </Grid>
            );
          })}
        </Grid>
      </CardContent>
    </Card>
  );
}

function BookingDialog({
  isStaff,
  onClose,
  onDone,
}: {
  isStaff: boolean;
  onClose: () => void;
  onDone: () => void;
}) {
  const { data: vehicles } = useFetch<Vehicle[]>(
    () => api.get('/api/vehicles').then((r) => r.data),
    [],
  );
  const { data: packages } = useFetch<ServicePackage[]>(
    () => api.get('/api/service-packages', { params: { activeOnly: true } }).then((r) => r.data)
      .catch(() => []),
    [],
  );
  const { data: customers } = useFetch<UserResponse[]>(
    () => (isStaff ? api.get('/api/users').then((r) => r.data).catch(() => []) : Promise.resolve([])),
    [isStaff],
  );

  const [customerUserId, setCustomerUserId] = useState<number | ''>('');
  const [vehicleId, setVehicleId] = useState<number | ''>('');
  const [scheduledDate, setScheduledDate] = useState(isoDate(1));
  const [scheduledTime, setScheduledTime] = useState('09:00');
  const [durationMinutes, setDurationMinutes] = useState('60');
  const [description, setDescription] = useState('');
  const [servicePackageId, setServicePackageId] = useState<number | ''>('');
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async () => {
    setBusy(true);
    setErr(null);
    try {
      await api.post('/api/appointments', {
        customerUserId: customerUserId === '' ? null : customerUserId,
        vehicleId: vehicleId === '' ? null : vehicleId,
        scheduledDate,
        scheduledTime: scheduledTime || null,
        durationMinutes: Number(durationMinutes),
        description,
        servicePackageId: servicePackageId === '' ? null : servicePackageId,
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
      <DialogTitle>Book a slot</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          {isStaff && (
            <TextField
              select
              label="Customer"
              helperText="Leave blank to book for yourself"
              value={customerUserId}
              onChange={(e) => setCustomerUserId(Number(e.target.value))}
            >
              <MenuItem value="">Me</MenuItem>
              {(customers ?? []).map((c) => (
                <MenuItem key={c.id} value={c.id}>
                  {c.fullName} ({c.username})
                </MenuItem>
              ))}
            </TextField>
          )}
          <TextField
            select
            label="Vehicle"
            value={vehicleId}
            onChange={(e) => setVehicleId(Number(e.target.value))}
          >
            {(vehicles ?? []).map((v) => (
              <MenuItem key={v.id} value={v.id}>
                {v.year} {v.make} {v.model} ({v.licensePlate})
              </MenuItem>
            ))}
          </TextField>
          <Stack direction="row" spacing={2}>
            <TextField
              label="Date"
              type="date"
              InputLabelProps={{ shrink: true }}
              value={scheduledDate}
              onChange={(e) => setScheduledDate(e.target.value)}
            />
            <TextField
              label="Time"
              type="time"
              InputLabelProps={{ shrink: true }}
              value={scheduledTime}
              onChange={(e) => setScheduledTime(e.target.value)}
            />
            <TextField
              label="Minutes"
              type="number"
              sx={{ width: 110 }}
              value={durationMinutes}
              onChange={(e) => setDurationMinutes(e.target.value)}
            />
          </Stack>
          <TextField
            select
            label="Service package"
            helperText="Optional — sets expectations for the slot"
            value={servicePackageId}
            onChange={(e) => {
              const id = Number(e.target.value);
              setServicePackageId(id);
              const chosen = (packages ?? []).find((p) => p.id === id);
              if (chosen && !description) {
                setDescription(chosen.name);
                setDurationMinutes(String(Math.max(Math.round(chosen.labourHours * 60), 30)));
              }
            }}
          >
            <MenuItem value="">None</MenuItem>
            {(packages ?? []).map((p) => (
              <MenuItem key={p.id} value={p.id}>
                {p.name}
              </MenuItem>
            ))}
          </TextField>
          <TextField
            label="What needs doing"
            multiline
            minRows={3}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
          />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={submit} disabled={busy || !description}>
          Request booking
        </Button>
      </DialogActions>
    </Dialog>
  );
}
