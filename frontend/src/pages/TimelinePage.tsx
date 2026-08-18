import { useState } from 'react';
import {
  Button,
  Card,
  CardContent,
  List,
  ListItem,
  ListItemText,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { api, errorMessage } from '../api/client';
import { PageHeader, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import { dateTime } from '../format';
import type { TimelineEvent } from '../types';

export default function TimelinePage() {
  const [assetType, setAssetType] = useState<'equipment' | 'vehicle'>('equipment');
  const [assetId, setAssetId] = useState('1');
  const [events, setEvents] = useState<TimelineEvent[]>([]);
  const [err, setErr] = useState<string | null>(null);
  const [loaded, setLoaded] = useState(false);

  const load = async () => {
    setErr(null);
    try {
      const { data } = await api.get<TimelineEvent[]>(`/api/timeline/${assetType}/${assetId}`);
      setEvents(data);
      setLoaded(true);
    } catch (e) {
      setErr(errorMessage(e));
    }
  };

  return (
    <>
      <PageHeader title="Equipment Timeline" subtitle="Chronological maintenance history of an asset" />
      <Card sx={{ mb: 2 }}>
        <CardContent>
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} alignItems="center">
            <TextField
              select
              size="small"
              label="Asset type"
              value={assetType}
              onChange={(e) => setAssetType(e.target.value as 'equipment' | 'vehicle')}
            >
              <MenuItem value="equipment">Equipment</MenuItem>
              <MenuItem value="vehicle">Vehicle</MenuItem>
            </TextField>
            <TextField size="small" label="Asset id" value={assetId} onChange={(e) => setAssetId(e.target.value)} />
            <Button variant="contained" onClick={load}>
              Load
            </Button>
          </Stack>
        </CardContent>
      </Card>

      {err && <ErrorAlert error={err} />}

      {loaded && (
        <Card>
          <List>
            {events.length === 0 && (
              <ListItem>
                <ListItemText primary="No events for this asset." />
              </ListItem>
            )}
            {events.map((e, i) => (
              <ListItem key={i} divider>
                <ListItemText
                  primary={
                    <Stack direction="row" spacing={1} alignItems="center">
                      <Typography>{e.title}</Typography>
                      <StatusChip value={e.status} />
                    </Stack>
                  }
                  secondary={`${e.type.replace(/_/g, ' ')} · WO #${e.workOrderId} · ${dateTime(e.at)}`}
                />
              </ListItem>
            ))}
          </List>
        </Card>
      )}
    </>
  );
}
