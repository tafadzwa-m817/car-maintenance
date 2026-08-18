import { useState } from 'react';
import {
  Button,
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
import { LineChart } from '@mui/x-charts/LineChart';
import { api, errorMessage } from '../api/client';
import { PageHeader, ErrorAlert } from '../components/StateViews';
import { dateTime } from '../format';
import type { TwinReading, TwinSnapshot } from '../types';

export default function DigitalTwinPage() {
  const [assetType, setAssetType] = useState('VEHICLE');
  const [assetId, setAssetId] = useState('1');
  const [snapshot, setSnapshot] = useState<TwinSnapshot | null>(null);
  const [metric, setMetric] = useState<string>('');
  const [history, setHistory] = useState<TwinReading[]>([]);
  const [err, setErr] = useState<string | null>(null);

  const loadSnapshot = async () => {
    setErr(null);
    setHistory([]);
    setMetric('');
    try {
      const { data } = await api.get<TwinSnapshot>(`/api/twin/${assetType}/${assetId}/snapshot`);
      setSnapshot(data);
    } catch (e) {
      setErr(errorMessage(e));
      setSnapshot(null);
    }
  };

  const loadHistory = async (m: string) => {
    setMetric(m);
    try {
      const { data } = await api.get<TwinReading[]>(
        `/api/twin/${assetType}/${assetId}/metrics/${m}/history`,
      );
      // API returns newest-first; reverse for a left-to-right time axis.
      setHistory([...data].reverse());
    } catch (e) {
      setErr(errorMessage(e));
    }
  };

  const metrics = snapshot ? Object.entries(snapshot.metrics) : [];

  return (
    <>
      <PageHeader title="Digital Twin" subtitle="Live asset state from telemetry" />
      <Card sx={{ mb: 2 }}>
        <CardContent>
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} alignItems="center">
            <TextField
              select
              label="Asset type"
              size="small"
              value={assetType}
              onChange={(e) => setAssetType(e.target.value)}
            >
              <MenuItem value="VEHICLE">Vehicle</MenuItem>
              <MenuItem value="EQUIPMENT">Equipment</MenuItem>
            </TextField>
            <TextField
              label="Asset id"
              size="small"
              value={assetId}
              onChange={(e) => setAssetId(e.target.value)}
            />
            <Button variant="contained" onClick={loadSnapshot}>
              Load snapshot
            </Button>
          </Stack>
        </CardContent>
      </Card>

      {err && <ErrorAlert error={err} />}

      {snapshot && (
        <Grid container spacing={2}>
          <Grid item xs={12} md={5}>
            <Card>
              <CardContent>
                <Typography variant="h6" gutterBottom>
                  Current metrics
                </Typography>
                {metrics.length === 0 ? (
                  <Typography color="text.secondary">No telemetry yet.</Typography>
                ) : (
                  <Table size="small">
                    <TableHead>
                      <TableRow>
                        <TableCell>Metric</TableCell>
                        <TableCell align="right">Value</TableCell>
                        <TableCell>Updated</TableCell>
                        <TableCell />
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {metrics.map(([key, m]) => (
                        <TableRow key={key} hover>
                          <TableCell>{key}</TableCell>
                          <TableCell align="right">
                            {m.value} {m.unit ?? ''}
                          </TableCell>
                          <TableCell>{dateTime(m.recordedAt)}</TableCell>
                          <TableCell>
                            <Button size="small" onClick={() => loadHistory(key)}>
                              History
                            </Button>
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                )}
              </CardContent>
            </Card>
          </Grid>
          <Grid item xs={12} md={7}>
            <Card>
              <CardContent>
                <Typography variant="h6" gutterBottom>
                  {metric ? `History — ${metric}` : 'Select a metric'}
                </Typography>
                {history.length > 0 && (
                  <LineChart
                    height={320}
                    xAxis={[{ scaleType: 'point', data: history.map((h) => dateTime(h.recordedAt)) }]}
                    series={[{ data: history.map((h) => h.value), label: metric, color: '#00897b' }]}
                  />
                )}
              </CardContent>
            </Card>
          </Grid>
        </Grid>
      )}
    </>
  );
}
