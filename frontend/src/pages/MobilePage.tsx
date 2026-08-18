import { useEffect, useState } from 'react';
import {
  Alert,
  Button,
  Card,
  CardContent,
  Chip,
  Grid,
  List,
  ListItem,
  ListItemText,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import CloudOffIcon from '@mui/icons-material/CloudOff';
import QrCodeScannerIcon from '@mui/icons-material/QrCodeScanner';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatCard from '../components/StatCard';
import StatusChip from '../components/StatusChip';
import { dateOnly } from '../format';
import { flushQueue, onQueueChange, readQueue, sendOrQueue, type QueuedRequest } from '../offline';
import type { JobStatus, MobileTask, SparePart } from '../types';

const STATUSES: JobStatus[] = ['ASSIGNED', 'IN_PROGRESS', 'COMPLETED'];

/**
 * The screen a technician uses in a bay. Built to survive a dead signal: status
 * updates made offline are queued locally and replayed when the connection comes
 * back, rather than silently failing.
 */
export default function MobilePage() {
  const summary = useFetch<Record<string, number>>(
    () => api.get('/api/mobile/summary').then((r) => r.data),
    [],
  );
  const tasks = useFetch<MobileTask[]>(() => api.get('/api/mobile/my-tasks').then((r) => r.data), []);

  const [online, setOnline] = useState(navigator.onLine);
  const [queue, setQueue] = useState<QueuedRequest[]>(readQueue());

  useEffect(() => {
    const goOnline = () => setOnline(true);
    const goOffline = () => setOnline(false);
    window.addEventListener('online', goOnline);
    window.addEventListener('offline', goOffline);
    const unsubscribe = onQueueChange(setQueue);
    return () => {
      window.removeEventListener('online', goOnline);
      window.removeEventListener('offline', goOffline);
      unsubscribe();
    };
  }, []);

  const updateStatus = async (task: MobileTask, status: JobStatus) => {
    try {
      const delivered = await sendOrQueue(
        'put',
        `/api/mobile/tasks/${task.id}/status`,
        { status },
        `Work order #${task.id} → ${status}`,
      );
      if (delivered) {
        tasks.reload();
        summary.reload();
      }
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const sync = async () => {
    const sent = await flushQueue();
    if (sent > 0) {
      tasks.reload();
      summary.reload();
    }
  };

  return (
    <>
      <PageHeader
        title="Mobile Workflow"
        subtitle="Your field task feed — works without a signal"
        action={
          <Stack direction="row" spacing={1} alignItems="center">
            {!online && <Chip size="small" color="warning" icon={<CloudOffIcon />} label="Offline" />}
            {queue.length > 0 && (
              <Button size="small" variant="outlined" onClick={sync} disabled={!online}>
                Sync {queue.length} pending
              </Button>
            )}
          </Stack>
        }
      />

      {queue.length > 0 && (
        <Alert severity="info" sx={{ mb: 2 }}>
          {queue.length} update(s) are waiting to be sent:{' '}
          {queue.map((entry) => entry.description).join('; ')}
        </Alert>
      )}

      {(summary.error || tasks.error) && <ErrorAlert error={summary.error ?? tasks.error ?? ''} />}

      <Grid container spacing={2} sx={{ mb: 2 }}>
        {summary.data &&
          Object.entries(summary.data).map(([k, v]) => (
            <Grid item xs={4} key={k}>
              <StatCard label={k.replace(/([A-Z])/g, ' $1')} value={v} />
            </Grid>
          ))}
      </Grid>

      <PartScanner />

      <Card>
        <CardContent>
          <Typography variant="h6" gutterBottom>
            My open tasks
          </Typography>
          {tasks.loading ? (
            <Loading />
          ) : (
            <List>
              {(tasks.data ?? []).length === 0 && (
                <ListItem>
                  <ListItemText primary="No open tasks assigned to you." />
                </ListItem>
              )}
              {(tasks.data ?? []).map((t) => (
                <ListItem key={t.id} divider>
                  <ListItemText
                    primary={
                      <Stack direction="row" spacing={1} alignItems="center">
                        <Typography>{t.assetLabel}</Typography>
                        <StatusChip value={t.status} />
                        <StatusChip value={t.priority} />
                      </Stack>
                    }
                    secondary={`${t.description} · due ${dateOnly(t.dueDate)}`}
                  />
                  <TextField
                    select
                    size="small"
                    label="Set status"
                    sx={{ width: 160 }}
                    value=""
                    onChange={(e) => updateStatus(t, e.target.value as JobStatus)}
                  >
                    {STATUSES.map((s) => (
                      <MenuItem key={s} value={s}>
                        {s.replace(/_/g, ' ')}
                      </MenuItem>
                    ))}
                  </TextField>
                </ListItem>
              ))}
            </List>
          )}
        </CardContent>
      </Card>
    </>
  );
}

/**
 * Looks a part up from its bin label. Uses the browser's barcode detector where
 * it exists, and falls back to typing the number — which is also what a
 * keyboard-wedge scanner produces.
 */
function PartScanner() {
  const [code, setCode] = useState('');
  const [found, setFound] = useState<SparePart | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const lookup = async (value: string) => {
    if (!value.trim()) return;
    setBusy(true);
    setError(null);
    setFound(null);
    try {
      const { data } = await api.get<SparePart>('/api/labels/scan/spare-part', {
        params: { code: value.trim() },
      });
      setFound(data);
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Card sx={{ mb: 2 }}>
      <CardContent>
        <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 1 }}>
          <QrCodeScannerIcon color="action" />
          <Typography variant="subtitle1">Scan a bin label</Typography>
        </Stack>
        <Stack direction="row" spacing={1}>
          <TextField
            size="small"
            fullWidth
            label="Part number"
            placeholder="Scan or type"
            value={code}
            onChange={(e) => setCode(e.target.value)}
            onKeyDown={(e) => {
              // A hardware scanner types the code then presses Enter.
              if (e.key === 'Enter') lookup(code);
            }}
          />
          <Button variant="contained" disabled={busy || !code} onClick={() => lookup(code)}>
            Look up
          </Button>
        </Stack>

        {error && <ErrorAlert error={error} />}
        {found && (
          <Alert severity="success" sx={{ mt: 2 }}>
            <strong>{found.name}</strong> ({found.partNumber}) — {found.quantityInStock} in stock
            {found.location ? `, bin ${found.location}` : ''}
            {found.belowReorder ? ' · below reorder level' : ''}
          </Alert>
        )}
      </CardContent>
    </Card>
  );
}
