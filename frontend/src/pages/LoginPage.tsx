import { useState, type FormEvent } from 'react';
import { Link as RouterLink, useNavigate } from 'react-router-dom';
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
import { useAuth } from '../auth/AuthContext';
import { errorMessage } from '../api/client';

export default function LoginPage() {
  const { login, verifyMfa, user } = useAuth();
  const navigate = useNavigate();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  // Set once the password is accepted but a second factor is outstanding.
  const [mfaToken, setMfaToken] = useState<string | null>(null);
  const [code, setCode] = useState('');

  if (user) {
    navigate('/', { replace: true });
  }

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const challenge = await login(username, password);
      if (challenge) {
        setMfaToken(challenge.mfaToken);
        return;
      }
      navigate('/', { replace: true });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const submitCode = async (e: FormEvent) => {
    e.preventDefault();
    if (!mfaToken) return;
    setBusy(true);
    setError(null);
    try {
      await verifyMfa(mfaToken, code);
      navigate('/', { replace: true });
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
      <Card sx={{ width: 400, maxWidth: '100%' }}>
        <CardContent sx={{ p: 4 }}>
          <Typography variant="h5" align="center" color="primary" gutterBottom>
            🔧 Car Maintenance System
          </Typography>
          <Typography variant="body2" align="center" color="text.secondary" sx={{ mb: 3 }}>
            Sign in to continue
          </Typography>
          {mfaToken ? (
            <form onSubmit={submitCode}>
              <Stack spacing={2}>
                {error && <Alert severity="error">{error}</Alert>}
                <Typography variant="body2" color="text.secondary" align="center">
                  Enter the six-digit code from your authenticator app.
                </Typography>
                <TextField
                  label="Authentication code"
                  value={code}
                  onChange={(e) => setCode(e.target.value)}
                  inputProps={{ inputMode: 'numeric', maxLength: 6, style: { letterSpacing: '0.4em' } }}
                  autoFocus
                  required
                />
                <Button type="submit" variant="contained" size="large" disabled={busy || code.length < 6}>
                  {busy ? 'Verifying…' : 'Verify'}
                </Button>
                <Link
                  component="button"
                  type="button"
                  variant="body2"
                  onClick={() => {
                    setMfaToken(null);
                    setCode('');
                    setError(null);
                  }}
                >
                  Start over
                </Link>
              </Stack>
            </form>
          ) : (
            <form onSubmit={submit}>
              <Stack spacing={2}>
                {error && <Alert severity="error">{error}</Alert>}
                <TextField
                  label="Username"
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  autoFocus
                  required
                />
                <TextField
                  label="Password"
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                />
                <Button type="submit" variant="contained" size="large" disabled={busy}>
                  {busy ? 'Signing in…' : 'Sign in'}
                </Button>
                <Link component={RouterLink} to="/forgot-password" align="center" variant="body2">
                  Forgot your password?
                </Link>
              </Stack>
            </form>
          )}
          <Alert severity="info" sx={{ mt: 3 }}>
            Demo accounts: <strong>admin</strong>, <strong>manager</strong>,{' '}
            <strong>mechanic</strong>, <strong>customer</strong>. There is no built-in password —
            a one-time one is printed in the server console at first startup, and each account
            chooses its own on first sign-in.
          </Alert>
        </CardContent>
      </Card>
    </Box>
  );
}
