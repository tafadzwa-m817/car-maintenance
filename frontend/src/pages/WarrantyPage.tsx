import { useState } from 'react';
import {
  Card,
  CardContent,
  Chip,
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
import StatusChip from '../components/StatusChip';
import { dateOnly } from '../format';
import type { WarrantyCoverage } from '../types';

/**
 * Warranty is derived from completed work orders rather than stored separately,
 * so this view can never drift from the job history it is built on.
 */
export default function WarrantyPage() {
  const [vehicleId, setVehicleId] = useState<'all' | number>('all');

  const { data, loading, error } = useFetch<WarrantyCoverage[]>(
    () => api.get('/api/warranty/active').then((r) => r.data),
    [],
  );

  const shown =
    vehicleId === 'all' ? (data ?? []) : (data ?? []).filter((c) => c.vehicleId === vehicleId);

  return (
    <>
      <PageHeader
        title="Warranty"
        subtitle="Live labour and parts cover, derived from completed work orders"
        action={
          <TextField
            select
            size="small"
            label="Vehicle"
            sx={{ minWidth: 260 }}
            value={vehicleId}
            onChange={(e) =>
              setVehicleId(e.target.value === 'all' ? 'all' : Number(e.target.value))
            }
          >
            <MenuItem value="all">All vehicles</MenuItem>
            {(data ?? []).map((c) => (
              <MenuItem key={c.vehicleId} value={c.vehicleId}>
                {c.vehicleLabel}
              </MenuItem>
            ))}
          </TextField>
        }
      />

      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : shown.length === 0 ? (
        <Card>
          <CardContent>
            <Typography color="text.secondary">
              Nothing is under warranty right now. Cover starts when a work order is completed.
            </Typography>
          </CardContent>
        </Card>
      ) : (
        <Stack spacing={2}>
          {shown.map((coverage) => (
            <Card key={coverage.vehicleId}>
              <CardContent>
                <Stack direction="row" spacing={2} alignItems="center" sx={{ mb: 1 }}>
                  <Typography variant="subtitle1">{coverage.vehicleLabel}</Typography>
                  {coverage.currentMileage != null && (
                    <Chip
                      size="small"
                      variant="outlined"
                      label={`${coverage.currentMileage.toLocaleString()} km`}
                    />
                  )}
                </Stack>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Cover</TableCell>
                      <TableCell>Work order</TableCell>
                      <TableCell>Description</TableCell>
                      <TableCell>Until</TableCell>
                      <TableCell align="right">Days left</TableCell>
                      <TableCell align="right">Mileage limit</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {coverage.items.map((item, i) => (
                      <TableRow key={`${item.kind}-${item.workOrderId}-${i}`}>
                        <TableCell>
                          <StatusChip value={item.kind} />
                        </TableCell>
                        <TableCell>#{item.workOrderId}</TableCell>
                        <TableCell>{item.description}</TableCell>
                        <TableCell>{dateOnly(item.warrantyUntil)}</TableCell>
                        <TableCell align="right">{item.daysRemaining}</TableCell>
                        <TableCell align="right">
                          {item.warrantyUntilMileage != null
                            ? `${item.warrantyUntilMileage.toLocaleString()} km${
                                item.mileageExceeded ? ' (exceeded)' : ''
                              }`
                            : '—'}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </CardContent>
            </Card>
          ))}
        </Stack>
      )}
    </>
  );
}
