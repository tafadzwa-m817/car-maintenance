import { useState } from 'react';
import {
  Alert,
  Button,
  Card,
  CardContent,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import { dateOnly, dateTime } from '../format';
import type { CurrencyConfig, ExchangeRate } from '../types';

/**
 * Rates are append-only: a new row supersedes the previous one from its effective
 * date, and documents keep the rate they were written at.
 */
export default function CurrencyPage() {
  const { data: config } = useFetch<CurrencyConfig>(
    () => api.get('/api/exchange-rates/currencies').then((r) => r.data),
    [],
  );
  const { data, loading, error, reload } = useFetch<ExchangeRate[]>(
    () => api.get('/api/exchange-rates').then((r) => r.data),
    [],
  );

  const [currency, setCurrency] = useState('');
  const [rate, setRate] = useState('');
  const [effectiveFrom, setEffectiveFrom] = useState(new Date().toISOString().slice(0, 10));
  const [source, setSource] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const nonBase = (config?.supported ?? []).filter((c) => c !== config?.base);

  const submit = async () => {
    setBusy(true);
    setFormError(null);
    try {
      await api.post('/api/exchange-rates', {
        currency,
        rate: Number(rate),
        effectiveFrom,
        source: source || null,
      });
      setRate('');
      setSource('');
      reload();
    } catch (e) {
      setFormError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  const columns: GridColDef[] = [
    { field: 'currency', headerName: 'Currency', width: 110 },
    {
      field: 'rate',
      headerName: `Per 1 ${config?.base ?? 'base'}`,
      width: 160,
      renderCell: (p) => <>{p.value as number}</>,
    },
    {
      field: 'effectiveFrom',
      headerName: 'Effective from',
      width: 140,
      renderCell: (p) => <>{dateOnly(p.value as string)}</>,
    },
    { field: 'source', headerName: 'Source', flex: 1, minWidth: 160 },
    {
      field: 'createdAt',
      headerName: 'Recorded',
      width: 180,
      renderCell: (p) => <>{dateTime(p.value as string)}</>,
    },
  ];

  return (
    <>
      <PageHeader
        title="Currencies"
        subtitle={`Base currency ${config?.base ?? '—'} · dual pricing for ${nonBase.join(', ') || 'none configured'}`}
      />

      <Card sx={{ mb: 2 }}>
        <CardContent>
          <Typography variant="subtitle1" gutterBottom>
            Record a rate
          </Typography>
          <Alert severity="info" sx={{ mb: 2 }}>
            Rates are never edited. Recording a new one supersedes the previous from its effective
            date; invoices and quotations keep whatever rate applied when they were raised.
          </Alert>
          {formError && <ErrorAlert error={formError} />}
          <Stack direction="row" spacing={2} flexWrap="wrap" useFlexGap alignItems="flex-start">
            <TextField
              select
              label="Currency"
              sx={{ width: 140 }}
              value={currency}
              onChange={(e) => setCurrency(e.target.value)}
            >
              {nonBase.map((c) => (
                <MenuItem key={c} value={c}>
                  {c}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              label={`Units per 1 ${config?.base ?? ''}`}
              type="number"
              sx={{ width: 200 }}
              value={rate}
              onChange={(e) => setRate(e.target.value)}
            />
            <TextField
              label="Effective from"
              type="date"
              InputLabelProps={{ shrink: true }}
              value={effectiveFrom}
              onChange={(e) => setEffectiveFrom(e.target.value)}
            />
            <TextField
              label="Source"
              placeholder="RBZ auction"
              value={source}
              onChange={(e) => setSource(e.target.value)}
            />
            <Button
              variant="contained"
              sx={{ height: 56 }}
              disabled={busy || !currency || !rate}
              onClick={submit}
            >
              Record
            </Button>
          </Stack>
        </CardContent>
      </Card>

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
    </>
  );
}
