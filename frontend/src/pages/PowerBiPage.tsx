import { useState } from 'react';
import {
  Alert,
  Button,
  Card,
  CardContent,
  Chip,
  Stack,
  Typography,
} from '@mui/material';
import { api, errorMessage } from '../api/client';
import { PageHeader } from '../components/StateViews';

const FEEDS = [
  { label: 'Work orders', path: '/api/powerbi/work-orders' },
  { label: 'Invoices', path: '/api/powerbi/invoices' },
];

export default function PowerBiPage() {
  const [preview, setPreview] = useState<{ path: string; count: number } | null>(null);
  const [err, setErr] = useState<string | null>(null);

  const check = async (path: string) => {
    setErr(null);
    try {
      const { data } = await api.get<unknown[]>(path);
      setPreview({ path, count: data.length });
    } catch (e) {
      setErr(errorMessage(e));
    }
  };

  return (
    <>
      <PageHeader title="Power BI" subtitle="Flat JSON feeds for BI tools" />
      <Alert severity="info" sx={{ mb: 2 }}>
        Connect Power BI Desktop via <strong>Get Data → Web</strong> to these endpoints (send the
        JWT as an <code>Authorization: Bearer</code> header). Each returns a flat, denormalized row
        set ready for modelling.
      </Alert>
      <Stack spacing={2}>
        {FEEDS.map((f) => (
          <Card key={f.path}>
            <CardContent>
              <Stack direction="row" alignItems="center" justifyContent="space-between" flexWrap="wrap" gap={1}>
                <Stack>
                  <Typography variant="h6">{f.label}</Typography>
                  <Typography variant="body2" color="text.secondary">
                    <code>{f.path}</code>
                  </Typography>
                </Stack>
                <Stack direction="row" spacing={1} alignItems="center">
                  {preview?.path === f.path && (
                    <Chip color="success" label={`${preview.count} rows`} />
                  )}
                  <Button variant="outlined" onClick={() => check(f.path)}>
                    Preview count
                  </Button>
                </Stack>
              </Stack>
            </CardContent>
          </Card>
        ))}
      </Stack>
      {err && (
        <Alert severity="error" sx={{ mt: 2 }}>
          {err}
        </Alert>
      )}
    </>
  );
}
