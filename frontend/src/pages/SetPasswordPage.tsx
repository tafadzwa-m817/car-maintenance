import { useState, type FormEvent } from 'react';
import { Link as RouterLink, useNavigate, useSearchParams } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Link,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { Loading } from '../components/StateViews';
import type { TokenInfo } from '../types';

const MIN_LENGTH = 8;

/**
 * Where a user chooses their own password — the only place one is ever set apart
 * from self-registration. Serves both an invitation to a new account and a reset
 * of an existing one, wording itself from the link's purpose.
 */
export default function SetPasswordPage() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const token = params.get('token') ?? '';

  const { data: info, loading } = useFetch<TokenInfo | null>(
    () =>
      token
        ? api.get('/api/auth/token-info', { params: { token } }).then((r) => r.data)
        : Promise.resolve(null),
    [token],
  );

  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(false);

  const invitation = info?.purpose === 'INVITATION';

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (newPassword !== confirmPassword) {
      setError('The two passwords do not match.');
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await api.post('/api/auth/reset-password', { token, newPassword });
      setDone(true);
      setTimeout(() => navigate('/login', { replace: true }), 2000);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Box
      sx={{
        minHeight: '100vh',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        bgcolor: 'background.default',
        p: 2,
      }}
    >
      <Card sx={{ width: 420, maxWidth: '100%' }}>
        <CardContent sx={{ p: 4 }}>
          {loading ? (
            <Loading label="Checking your link…" />
          ) : !token || !info?.valid ? (
            <Stack spacing={2}>
              <Typography variant="h6" align="center">
                This link doesn’t work
              </Typography>
              <Alert severity="error">
                It may have already been used, or it may have expired. Ask for a new one.
              </Alert>
              <Link component={RouterLink} to="/forgot-password" align="center">
                Send me a new link
              </Link>
              <Link component={RouterLink} to="/login" align="center" variant="body2">
                Back to sign in
              </Link>
            </Stack>
          ) : done ? (
            <Alert severity="success">
              Your password is set. Taking you to the sign-in page…
            </Alert>
          ) : (
            <form onSubmit={submit}>
              <Stack spacing={2}>
                <Typography variant="h6" align="center">
                  {invitation ? 'Welcome — choose your password' : 'Choose a new password'}
                </Typography>
                <Typography variant="body2" color="text.secondary" align="center">
                  {invitation
                    ? `Hi ${info.fullName}, an account has been created for you. Pick a password only you know.`
                    : `Hi ${info.fullName}, pick a new password below.`}
                </Typography>

                {error && <Alert severity="error">{error}</Alert>}

                <TextField
                  label="New password"
                  type="password"
                  helperText={`At least ${MIN_LENGTH} characters`}
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  autoFocus
                  required
                />
                <TextField
                  label="Confirm new password"
                  type="password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  required
                />
                <Button
                  type="submit"
                  variant="contained"
                  disabled={busy || newPassword.length < MIN_LENGTH}
                >
                  {busy ? 'Saving…' : invitation ? 'Activate my account' : 'Set new password'}
                </Button>
              </Stack>
            </form>
          )}
        </CardContent>
      </Card>
    </Box>
  );
}
