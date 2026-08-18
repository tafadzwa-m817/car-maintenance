import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  Card,
  CardContent,
  Grid,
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
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatCard from '../components/StatCard';
import StatusChip from '../components/StatusChip';
import AttachmentsPanel from '../components/AttachmentsPanel';
import { dateOnly, dateTime, money } from '../format';
import type { Vehicle, VehicleHistory } from '../types';

/**
 * The service logbook for one vehicle: work orders, the parts fitted, what was
 * billed and what was paid, merged onto a single timeline.
 */
export default function VehicleHistoryPage() {
  const [params, setParams] = useSearchParams();
  // Deep-linkable: the Vehicles page links straight to one vehicle's logbook.
  const [vehicleId, setVehicleId] = useState<number | ''>(
    params.get('vehicleId') ? Number(params.get('vehicleId')) : '',
  );

  const { data: vehicles, loading: loadingVehicles } = useFetch<Vehicle[]>(
    () => api.get('/api/vehicles').then((r) => r.data),
    [],
  );

  const { data, loading, error } = useFetch<VehicleHistory | null>(
    () =>
      vehicleId === ''
        ? Promise.resolve(null)
        : api.get(`/api/vehicles/${vehicleId}/history`).then((r) => r.data),
    [vehicleId],
  );

  return (
    <>
      <PageHeader
        title="Service History"
        subtitle="Everything that has happened to a vehicle, in one place"
        action={
          <TextField
            select
            size="small"
            label="Vehicle"
            sx={{ minWidth: 280 }}
            value={vehicleId}
            onChange={(e) => {
              const id = Number(e.target.value);
              setVehicleId(id);
              setParams({ vehicleId: String(id) });
            }}
          >
            {(vehicles ?? []).map((v) => (
              <MenuItem key={v.id} value={v.id}>
                {v.year} {v.make} {v.model} ({v.licensePlate})
              </MenuItem>
            ))}
          </TextField>
        }
      />

      {error && <ErrorAlert error={error} />}
      {loadingVehicles || loading ? (
        <Loading />
      ) : !data ? (
        <Card>
          <CardContent>
            <Typography color="text.secondary">Pick a vehicle to see its history.</Typography>
          </CardContent>
        </Card>
      ) : (
        <Stack spacing={3}>
          <Grid container spacing={2}>
            <Grid item xs={12} sm={6} md={3}>
              <StatCard label="Work orders" value={data.totalWorkOrders} />
            </Grid>
            <Grid item xs={12} sm={6} md={3}>
              <StatCard label="Open" value={data.openWorkOrders} />
            </Grid>
            <Grid item xs={12} sm={6} md={3}>
              <StatCard label="Total billed" value={money(data.totalBilled)} />
            </Grid>
            <Grid item xs={12} sm={6} md={3}>
              <StatCard label="Outstanding" value={money(data.totalOutstanding)} />
            </Grid>
          </Grid>

          <Card>
            <CardContent>
              <Typography variant="subtitle1">{data.vehicleLabel}</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
                Owner: {data.ownerName ?? '—'} · Odometer:{' '}
                {data.currentMileage != null ? `${data.currentMileage.toLocaleString()} km` : '—'} ·
                Last service: {dateOnly(data.lastServiceDate)}
              </Typography>

              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>When</TableCell>
                    <TableCell>Event</TableCell>
                    <TableCell>Ref</TableCell>
                    <TableCell>Detail</TableCell>
                    <TableCell>Status</TableCell>
                    <TableCell align="right">Amount</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {data.entries.map((entry, i) => (
                    <TableRow key={`${entry.kind}-${entry.referenceId}-${i}`}>
                      <TableCell>{dateTime(entry.at)}</TableCell>
                      <TableCell>{entry.kind.replace(/_/g, ' ')}</TableCell>
                      <TableCell>#{entry.referenceId}</TableCell>
                      <TableCell>
                        <Typography variant="body2">{entry.title}</Typography>
                        <Typography variant="caption" color="text.secondary">
                          {entry.detail}
                        </Typography>
                      </TableCell>
                      <TableCell>
                        <StatusChip value={entry.status} />
                      </TableCell>
                      <TableCell align="right">
                        {entry.amount != null ? money(entry.amount) : '—'}
                      </TableCell>
                    </TableRow>
                  ))}
                  {data.entries.length === 0 && (
                    <TableRow>
                      <TableCell colSpan={6}>
                        <Typography variant="body2" color="text.secondary">
                          Nothing recorded against this vehicle yet.
                        </Typography>
                      </TableCell>
                    </TableRow>
                  )}
                </TableBody>
              </Table>
            </CardContent>
          </Card>

          <AttachmentsPanel
            ownerType="VEHICLE"
            ownerId={data.vehicleId}
            title="Vehicle documents and photos"
          />
        </Stack>
      )}
    </>
  );
}
