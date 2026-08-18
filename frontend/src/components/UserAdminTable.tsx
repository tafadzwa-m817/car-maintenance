import { useState } from 'react';
import {
  Button,
  Card,
  Checkbox,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  Stack,
  Tooltip,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { Loading, ErrorAlert } from './StateViews';
import StatusChip from './StatusChip';
import type { Role, UserResponse } from '../types';

const ALL_ROLES: Role[] = ['ADMIN', 'MANAGER', 'MECHANIC', 'CUSTOMER'];

export default function UserAdminTable({ url }: { url: string }) {
  const { data, loading, error, reload } = useFetch<UserResponse[]>(
    () => api.get(url).then((r) => r.data),
    [url],
  );
  const [editing, setEditing] = useState<UserResponse | null>(null);
  const [roles, setRoles] = useState<Role[]>([]);

  const toggleEnabled = async (u: UserResponse) => {
    await api.put(`/api/users/${u.id}/enabled`, null, { params: { value: !u.enabled } });
    reload();
  };

  const openRoles = (u: UserResponse) => {
    setEditing(u);
    setRoles(u.roles);
  };

  const act = async (fn: () => Promise<{ data: { message?: string } }>, fallback: string) => {
    try {
      const { data: result } = await fn();
      alert(result?.message ?? fallback);
      reload();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const saveRoles = async () => {
    if (!editing) return;
    try {
      await api.put(`/api/users/${editing.id}/roles`, roles);
      setEditing(null);
      reload();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const columns: GridColDef[] = [
    { field: 'id', headerName: 'ID', width: 70 },
    { field: 'fullName', headerName: 'Name', flex: 1, minWidth: 150 },
    { field: 'username', headerName: 'Username', width: 130 },
    { field: 'email', headerName: 'Email', flex: 1, minWidth: 180 },
    {
      field: 'roles',
      headerName: 'Roles',
      flex: 1,
      minWidth: 180,
      renderCell: (p) => (
        <Stack direction="row" spacing={0.5}>
          {(p.value as Role[]).map((r) => (
            <StatusChip key={r} value={r === 'ADMIN' ? 'CRITICAL' : 'INFO'} />
          ))}
          <span style={{ marginLeft: 4 }}>{(p.value as Role[]).join(', ')}</span>
        </Stack>
      ),
    },
    {
      field: 'enabled',
      headerName: 'Enabled',
      width: 110,
      renderCell: (p) => <StatusChip value={p.value ? 'OPERATIONAL' : 'RETIRED'} />,
    },
    {
      field: 'mustChangePassword',
      headerName: 'Account',
      width: 150,
      sortable: false,
      // An account still waiting on its owner to choose a password cannot be used.
      renderCell: (p) => {
        const user = p.row as UserResponse;
        if (user.locked) return <Chip size="small" color="error" label="Locked" />;
        if (user.mustChangePassword) return <Chip size="small" color="warning" label="Awaiting setup" />;
        return <Chip size="small" variant="outlined" label="Active" />;
      },
    },
    {
      field: '__actions',
      headerName: 'Actions',
      width: 420,
      sortable: false,
      renderCell: (p) => {
        const user = p.row as UserResponse;
        return (
          <Stack direction="row" spacing={1}>
            <Button size="small" onClick={() => openRoles(user)}>
              Roles
            </Button>
            <Button
              size="small"
              color={user.enabled ? 'error' : 'success'}
              onClick={() => toggleEnabled(user)}
            >
              {user.enabled ? 'Disable' : 'Enable'}
            </Button>
            {user.mustChangePassword ? (
              <Tooltip title="Send a fresh invitation link">
                <Button
                  size="small"
                  onClick={() =>
                    act(() => api.post(`/api/users/${user.id}/resend-invitation`), 'Invitation sent.')
                  }
                >
                  Resend invite
                </Button>
              </Tooltip>
            ) : (
              <Tooltip title="Invalidate their password and email them a reset link">
                <Button
                  size="small"
                  onClick={() => {
                    if (!window.confirm(`Reset the password for ${user.fullName}? They will be emailed a link to choose a new one.`)) return;
                    act(() => api.post(`/api/users/${user.id}/reset-password`), 'Reset link sent.');
                  }}
                >
                  Reset password
                </Button>
              </Tooltip>
            )}
            {user.locked && (
              <Button
                size="small"
                color="warning"
                onClick={() => act(() => api.post(`/api/users/${user.id}/unlock`), 'Account unlocked.')}
              >
                Unlock
              </Button>
            )}
          </Stack>
        );
      },
    },
  ];

  if (loading) return <Loading />;

  return (
    <>
      {error && <ErrorAlert error={error} />}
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

      <Dialog open={Boolean(editing)} onClose={() => setEditing(null)}>
        <DialogTitle>Roles — {editing?.fullName}</DialogTitle>
        <DialogContent>
          <Stack>
            {ALL_ROLES.map((r) => (
              <FormControlLabel
                key={r}
                control={
                  <Checkbox
                    checked={roles.includes(r)}
                    onChange={(e) =>
                      setRoles((cur) => (e.target.checked ? [...cur, r] : cur.filter((x) => x !== r)))
                    }
                  />
                }
                label={r}
              />
            ))}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setEditing(null)}>Cancel</Button>
          <Button variant="contained" onClick={saveRoles}>
            Save
          </Button>
        </DialogActions>
      </Dialog>
    </>
  );
}
