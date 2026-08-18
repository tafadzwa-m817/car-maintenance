import { useState, type FormEvent } from 'react';
import { Link as RouterLink } from 'react-router-dom';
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

export default function ForgotPasswordPage() {
  const [usernameOrEmail, setUsernameOrEmail] = useState('');
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await api.post('/api/auth/forgot-password', { usernameOrEmail });
      setSent(true);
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
          <Typography variant="h6" align="center" gutterBottom>
            Reset your password
          </Typography>

          {sent ? (
            <Stack spacing={2}>
              <Alert severity="success">
                If that account exists, a reset link has been sent. The link expires shortly.
              </Alert>
              <Link component={RouterLink} to="/login" align="center">
                Back to sign in
              </Link>
            </Stack>
          ) : (
            <form onSubmit={submit}>
              <Stack spacing={2}>
                {error && <Alert severity="error">{error}</Alert>}
                <Typography variant="body2" color="text.secondary">
                  Enter your username or email address and we will send you a link.
                </Typography>
                <TextField
                  label="Username or email"
                  value={usernameOrEmail}
                  onChange={(e) => setUsernameOrEmail(e.target.value)}
                  autoFocus
                  required
                />
                <Button type="submit" variant="contained" disabled={busy}>
                  {busy ? 'Sending…' : 'Send reset link'}
                </Button>
                <Link component={RouterLink} to="/login" align="center" variant="body2">
                  Back to sign in
                </Link>
              </Stack>
            </form>
          )}
        </CardContent>
      </Card>
    </Box>
  );
}
