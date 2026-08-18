import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Divider,
  FormControlLabel,
  Stack,
  Switch,
  TextField,
  Typography,
} from '@mui/material';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { useAuth } from '../auth/AuthContext';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import { dateTime } from '../format';
import type { TotpSetup, UserResponse } from '../types';

export default function ProfilePage() {
  const { logout, clearPasswordChangeRequirement } = useAuth();
  const navigate = useNavigate();

  const { data, loading, error, reload } = useFetch<UserResponse>(
    () => api.get('/api/users/me').then((r) => r.data),
    [],
  );

  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [emailNotifications, setEmailNotifications] = useState(true);
  const [smsNotifications, setSmsNotifications] = useState(false);
  const [profileMessage, setProfileMessage] = useState<string | null>(null);
  const [profileError, setProfileError] = useState<string | null>(null);
  const [savingProfile, setSavingProfile] = useState(false);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [changingPassword, setChangingPassword] = useState(false);

  useEffect(() => {
    if (data) {
      setFullName(data.fullName);
      setEmail(data.email);
      setPhone(data.phone ?? '');
      setEmailNotifications(data.emailNotifications);
      setSmsNotifications(data.smsNotifications);
    }
  }, [data]);

  const saveProfile = async () => {
    setSavingProfile(true);
    setProfileError(null);
    setProfileMessage(null);
    try {
      await api.put('/api/users/me', {
        fullName,
        email,
        phone,
        emailNotifications,
        smsNotifications,
      });
      setProfileMessage('Profile updated.');
      reload();
    } catch (e) {
      setProfileError(errorMessage(e));
    } finally {
      setSavingProfile(false);
    }
  };

  const changePassword = async () => {
    if (newPassword !== confirmPassword) {
      setPasswordError('The two new passwords do not match.');
      return;
    }
    setChangingPassword(true);
    setPasswordError(null);
    try {
      await api.post('/api/auth/change-password', { currentPassword, newPassword });
      clearPasswordChangeRequirement();
      // The backend revokes every session on a password change, so sign in again.
      await logout();
      navigate('/login', { replace: true });
    } catch (e) {
      setPasswordError(errorMessage(e));
    } finally {
      setChangingPassword(false);
    }
  };

  if (loading) return <Loading />;

  return (
    <>
      <PageHeader title="My Profile" subtitle="Your details, notification preferences and password" />
      {error && <ErrorAlert error={error} />}

      {data?.mustChangePassword && (
        <Alert severity="warning" sx={{ mb: 2 }}>
          <strong>Choose your own password to continue.</strong> This account was created for you,
          or its password was reset. The rest of the system stays locked until you set one.
        </Alert>
      )}

      <Stack spacing={3} sx={{ maxWidth: 560 }}>
        <Card>
          <CardContent>
            <Typography variant="subtitle1" gutterBottom>
              Details
            </Typography>
            {profileError && <ErrorAlert error={profileError} />}
            {profileMessage && (
              <Alert severity="success" sx={{ mb: 2 }}>
                {profileMessage}
              </Alert>
            )}
            <Stack spacing={2}>
              <TextField label="Username" value={data?.username ?? ''} disabled />
              <TextField label="Full name" value={fullName} onChange={(e) => setFullName(e.target.value)} />
              <TextField label="Email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
              <TextField
                label="Mobile number"
                helperText="Used for SMS notifications"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
              />
              <FormControlLabel
                control={
                  <Switch
                    checked={emailNotifications}
                    onChange={(e) => setEmailNotifications(e.target.checked)}
                  />
                }
                label="Email me about work orders, schedules and billing"
              />
              <FormControlLabel
                control={
                  <Switch
                    checked={smsNotifications}
                    onChange={(e) => setSmsNotifications(e.target.checked)}
                    disabled={!phone}
                  />
                }
                label="Text me the same updates"
              />
              <Typography variant="caption" color="text.secondary">
                Roles: {data?.roles.join(', ')} · Last sign-in: {dateTime(data?.lastLoginAt)}
              </Typography>
              <Button variant="contained" onClick={saveProfile} disabled={savingProfile}>
                {savingProfile ? 'Saving…' : 'Save changes'}
              </Button>
            </Stack>
          </CardContent>
        </Card>

        <TwoFactorCard enabled={data?.totpEnabled ?? false} onChanged={reload} />

        <Card>
          <CardContent>
            <Typography variant="subtitle1" gutterBottom>
              Change password
            </Typography>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
              Changing your password signs you out everywhere.
            </Typography>
            <Divider sx={{ mb: 2 }} />
            {passwordError && <ErrorAlert error={passwordError} />}
            <Stack spacing={2}>
              <TextField
                label="Current password"
                type="password"
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
              />
              <TextField
                label="New password"
                type="password"
                helperText="At least 8 characters"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
              />
              <TextField
                label="Confirm new password"
                type="password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
              />
              <Button
                variant="contained"
                onClick={changePassword}
                disabled={changingPassword || !currentPassword || newPassword.length < 8}
              >
                {changingPassword ? 'Changing…' : 'Change password'}
              </Button>
            </Stack>
          </CardContent>
        </Card>
      </Stack>
    </>
  );
}


/**
 * Enrolling an authenticator. The secret is shown once, and two-factor is only
 * switched on after a code proves the app actually holds it — so a half-finished
 * enrolment can never lock anyone out.
 */
function TwoFactorCard({ enabled, onChanged }: { enabled: boolean; onChanged: () => void }) {
  const [setup, setSetup] = useState<TotpSetup | null>(null);
  const [code, setCode] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const run = async (fn: () => Promise<unknown>) => {
    setBusy(true);
    setError(null);
    try {
      await fn();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  const begin = () =>
    run(async () => {
      const { data } = await api.post<TotpSetup>('/api/auth/2fa/setup');
      setSetup(data);
      setMessage(null);
    });

  const confirm = () =>
    run(async () => {
      await api.post('/api/auth/2fa/enable', { code });
      setSetup(null);
      setCode('');
      setMessage('Two-factor authentication is on.');
      onChanged();
    });

  const disable = () =>
    run(async () => {
      await api.post('/api/auth/2fa/disable', { code });
      setCode('');
      setMessage('Two-factor authentication is off.');
      onChanged();
    });

  return (
    <Card>
      <CardContent>
        <Typography variant="subtitle1" gutterBottom>
          Two-factor authentication
        </Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
          {enabled
            ? 'A code from your authenticator app is required every time you sign in.'
            : 'Add a second step to sign-in using an authenticator app.'}
        </Typography>

        {error && <ErrorAlert error={error} />}
        {message && (
          <Alert severity="success" sx={{ mb: 2 }}>
            {message}
          </Alert>
        )}

        {enabled ? (
          <Stack spacing={2}>
            <TextField
              label="Authentication code"
              helperText="Confirms it is really you turning this off"
              value={code}
              onChange={(e) => setCode(e.target.value)}
              inputProps={{ inputMode: 'numeric', maxLength: 6 }}
            />
            <Button color="error" variant="outlined" disabled={busy || code.length < 6} onClick={disable}>
              Turn off two-factor
            </Button>
          </Stack>
        ) : setup ? (
          <Stack spacing={2}>
            <Typography variant="body2">
              Scan this with your authenticator app, then enter the code it shows.
            </Typography>
            <Box sx={{ textAlign: 'center' }}>
              <img src={setup.qrCodeDataUri} alt="Authenticator QR code" width={200} height={200} />
            </Box>
            <TextField
              label="Or enter this key manually"
              value={setup.secret}
              InputProps={{ readOnly: true }}
            />
            <TextField
              label="Code from your app"
              value={code}
              onChange={(e) => setCode(e.target.value)}
              inputProps={{ inputMode: 'numeric', maxLength: 6 }}
              autoFocus
            />
            <Stack direction="row" spacing={1}>
              <Button variant="contained" disabled={busy || code.length < 6} onClick={confirm}>
                Turn on two-factor
              </Button>
              <Button onClick={() => setSetup(null)}>Cancel</Button>
            </Stack>
          </Stack>
        ) : (
          <Button variant="outlined" disabled={busy} onClick={begin}>
            Set up two-factor
          </Button>
        )}
      </CardContent>
    </Card>
  );
}
