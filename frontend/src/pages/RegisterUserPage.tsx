import { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader } from '../components/StateViews';
import type { Branch, Role } from '../types';

const ROLES: Role[] = ['CUSTOMER', 'MECHANIC', 'MANAGER', 'ADMIN'];

const EMPTY = {
  fullName: '',
  username: '',
  email: '',
  role: 'MECHANIC' as Role,
  branchId: '' as number | '',
};

/**
 * Creating an account no longer means choosing someone else's password. The new
 * user is emailed an invitation link and picks their own, so nobody — including
 * the administrator doing this — ever knows it.
 */
export default function RegisterUserPage() {
  const [form, setForm] = useState(EMPTY);
  const [msg, setMsg] = useState<{ kind: 'success' | 'error'; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  const { data: branches } = useFetch<Branch[]>(
    () => api.get('/api/branches', { params: { activeOnly: true } }).then((r) => r.data),
    [],
  );

  const set = <K extends keyof typeof EMPTY>(key: K, value: (typeof EMPTY)[K]) =>
    setForm((f) => ({ ...f, [key]: value }));

  const submit = async () => {
    setBusy(true);
    setMsg(null);
    try {
      await api.post('/api/users', {
        username: form.username,
        email: form.email,
        fullName: form.fullName,
        role: form.role,
        branchId: form.branchId === '' ? null : form.branchId,
      });
      setMsg({
        kind: 'success',
        text: `Account created. An invitation to set a password has been sent to ${form.email}.`,
      });
      setForm(EMPTY);
    } catch (e) {
      setMsg({ kind: 'error', text: errorMessage(e) });
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <PageHeader
        title="Register User"
        subtitle="Create an account with any role — the user sets their own password"
      />
      <Box sx={{ maxWidth: 480 }}>
        <Card>
          <CardContent>
            <Stack spacing={2}>
              {msg && <Alert severity={msg.kind}>{msg.text}</Alert>}

              <Alert severity="info">
                No password is set here. The new user receives an invitation link and chooses one
                only they know.
              </Alert>

              <TextField
                label="Full name"
                value={form.fullName}
                onChange={(e) => set('fullName', e.target.value)}
              />
              <TextField
                label="Username"
                value={form.username}
                onChange={(e) => set('username', e.target.value)}
              />
              <TextField
                label="Email"
                type="email"
                helperText="The invitation is sent here"
                value={form.email}
                onChange={(e) => set('email', e.target.value)}
              />
              <TextField
                select
                label="Role"
                value={form.role}
                onChange={(e) => set('role', e.target.value as Role)}
              >
                {ROLES.map((r) => (
                  <MenuItem key={r} value={r}>
                    {r}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                select
                label="Home branch"
                value={form.branchId}
                onChange={(e) => set('branchId', Number(e.target.value))}
              >
                <MenuItem value="">None</MenuItem>
                {(branches ?? []).map((b) => (
                  <MenuItem key={b.id} value={b.id}>
                    {b.name}
                  </MenuItem>
                ))}
              </TextField>

              <Button
                variant="contained"
                onClick={submit}
                disabled={busy || !form.username || !form.email || !form.fullName}
              >
                {busy ? 'Creating…' : 'Create user and send invitation'}
              </Button>

              <Typography variant="caption" color="text.secondary">
                Invitation links expire after seven days. You can send a fresh one from Manage Users.
              </Typography>
            </Stack>
          </CardContent>
        </Card>
      </Box>
    </>
  );
}
