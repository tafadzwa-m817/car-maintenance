import { useState } from 'react';
import {
  Button,
  Card,
  CardContent,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Grid,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { useAuth } from '../auth/AuthContext';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import { money } from '../format';
import type { PremiumPlan } from '../types';

export default function PremiumPage() {
  const { hasRole } = useAuth();
  const isAdmin = hasRole('ADMIN');
  const isCustomer = hasRole('CUSTOMER');

  const { data, loading, error, reload } = useFetch<PremiumPlan[]>(
    () => api.get('/api/premium/plans').then((r) => r.data),
    [],
  );
  const [createOpen, setCreateOpen] = useState(false);

  const subscribe = async (planId: number) => {
    try {
      await api.post(`/api/premium/subscriptions/${planId}`);
      alert('Subscribed!');
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  return (
    <>
      <PageHeader
        title="Premium Maintenance"
        subtitle="Service plans and subscriptions"
        action={
          isAdmin && (
            <Button variant="contained" onClick={() => setCreateOpen(true)}>
              New plan
            </Button>
          )
        }
      />
      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : (
        <Grid container spacing={2}>
          {(data ?? []).map((plan) => (
            <Grid item xs={12} md={4} key={plan.id}>
              <Card sx={{ height: '100%' }}>
                <CardContent>
                  <Stack direction="row" justifyContent="space-between" alignItems="center">
                    <Typography variant="h6">{plan.name}</Typography>
                    {plan.tier && <Chip label={plan.tier} color="secondary" size="small" />}
                  </Stack>
                  <Typography variant="h4" sx={{ my: 1 }}>
                    {money(plan.monthlyPrice)}
                    <Typography component="span" variant="body2" color="text.secondary">
                      {' '}
                      / mo
                    </Typography>
                  </Typography>
                  <Typography variant="body2" color="text.secondary" sx={{ whiteSpace: 'pre-line', mb: 2 }}>
                    {plan.benefits}
                  </Typography>
                  {isCustomer && (
                    <Button variant="outlined" fullWidth onClick={() => subscribe(plan.id)}>
                      Subscribe
                    </Button>
                  )}
                </CardContent>
              </Card>
            </Grid>
          ))}
          {(data ?? []).length === 0 && (
            <Grid item xs={12}>
              <Typography color="text.secondary">No plans yet.</Typography>
            </Grid>
          )}
        </Grid>
      )}

      {createOpen && (
        <CreatePlanDialog
          onClose={() => setCreateOpen(false)}
          onCreated={() => {
            setCreateOpen(false);
            reload();
          }}
        />
      )}
    </>
  );
}

function CreatePlanDialog({ onClose, onCreated }: { onClose: () => void; onCreated: () => void }) {
  const [form, setForm] = useState({ name: '', tier: '', monthlyPrice: '', benefits: '' });
  const [err, setErr] = useState<string | null>(null);
  const set = (k: string, v: string) => setForm((f) => ({ ...f, [k]: v }));

  const save = async () => {
    setErr(null);
    try {
      await api.post('/api/premium/plans', {
        ...form,
        monthlyPrice: form.monthlyPrice ? Number(form.monthlyPrice) : 0,
      });
      onCreated();
    } catch (e) {
      setErr(errorMessage(e));
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>New premium plan</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <TextField label="Name" value={form.name} onChange={(e) => set('name', e.target.value)} />
          <TextField label="Tier" value={form.tier} onChange={(e) => set('tier', e.target.value)} />
          <TextField label="Monthly price" type="number" value={form.monthlyPrice} onChange={(e) => set('monthlyPrice', e.target.value)} />
          <TextField label="Benefits" multiline minRows={3} value={form.benefits} onChange={(e) => set('benefits', e.target.value)} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={save}>
          Create
        </Button>
      </DialogActions>
    </Dialog>
  );
}
