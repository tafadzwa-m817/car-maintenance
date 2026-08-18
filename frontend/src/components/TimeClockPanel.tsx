import { useState } from 'react';
import {
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import PlayArrowIcon from '@mui/icons-material/PlayArrow';
import StopIcon from '@mui/icons-material/Stop';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { ErrorAlert } from './StateViews';
import { dateTime } from '../format';
import type { TimeEntry } from '../types';

/**
 * Measured labour on a work order. Clocking on somewhere else closes whatever was
 * already running, so the totals can never double-count a period.
 */
export default function TimeClockPanel({ workOrderId }: { workOrderId: number }) {
  const { data, loading, error, reload } = useFetch<TimeEntry[]>(
    () => api.get(`/api/time/work-orders/${workOrderId}`).then((r) => r.data),
    [workOrderId],
  );
  const { data: current, reload: reloadCurrent } = useFetch<TimeEntry | null>(
    () =>
      api
        .get('/api/time/current')
        .then((r) => (r.status === 204 ? null : r.data))
        .catch(() => null),
    [],
  );

  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);

  const act = async (fn: () => Promise<unknown>) => {
    setBusy(true);
    setActionError(null);
    try {
      await fn();
      reload();
      reloadCurrent();
    } catch (e) {
      setActionError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  const onThisJob = current?.workOrderId === workOrderId;
  const closedHours = (data ?? [])
    .filter((entry) => !entry.open)
    .reduce((sum, entry) => sum + entry.hours, 0);

  return (
    <Card variant="outlined">
      <CardContent>
        <Stack direction="row" alignItems="center" justifyContent="space-between" sx={{ mb: 1 }}>
          <Box>
            <Typography variant="subtitle1">Time clock</Typography>
            <Typography variant="caption" color="text.secondary">
              {closedHours.toFixed(2)}h recorded
              {current && !onThisJob && ` · you are clocked on to #${current.workOrderId}`}
            </Typography>
          </Box>
          {onThisJob ? (
            <Button
              size="small"
              variant="contained"
              color="error"
              startIcon={<StopIcon />}
              disabled={busy}
              onClick={() => act(() => api.post('/api/time/clock-out'))}
            >
              Clock off
            </Button>
          ) : (
            <Button
              size="small"
              variant="contained"
              startIcon={<PlayArrowIcon />}
              disabled={busy}
              onClick={() => act(() => api.post('/api/time/clock-in', { workOrderId }))}
            >
              Clock on
            </Button>
          )}
        </Stack>

        {actionError && <ErrorAlert error={actionError} />}
        {error && <ErrorAlert error={error} />}

        {!loading && (data ?? []).length === 0 ? (
          <Typography variant="body2" color="text.secondary">
            Nobody has clocked time to this job yet.
          </Typography>
        ) : (
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Technician</TableCell>
                <TableCell>Started</TableCell>
                <TableCell>Ended</TableCell>
                <TableCell align="right">Hours</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {(data ?? []).map((entry) => (
                <TableRow key={entry.id}>
                  <TableCell>{entry.technicianName ?? `User ${entry.technicianUserId}`}</TableCell>
                  <TableCell>{dateTime(entry.startedAt)}</TableCell>
                  <TableCell>
                    {entry.open ? <Chip size="small" color="warning" label="Running" /> : dateTime(entry.endedAt)}
                  </TableCell>
                  <TableCell align="right">{entry.hours.toFixed(2)}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        )}
      </CardContent>
    </Card>
  );
}
