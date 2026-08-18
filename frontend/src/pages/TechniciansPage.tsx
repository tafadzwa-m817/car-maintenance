import { useState } from 'react';
import {
  Button,
  Card,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import type { Technician } from '../types';

export default function TechniciansPage() {
  const { data, loading, error, reload } = useFetch<Technician[]>(
    () => api.get('/api/technicians').then((r) => r.data),
    [],
  );
  const [editing, setEditing] = useState<Technician | null>(null);

  const columns: GridColDef[] = [
    { field: 'fullName', headerName: 'Name', flex: 1, minWidth: 150 },
    { field: 'specialization', headerName: 'Specialization', flex: 1, minWidth: 140 },
    { field: 'skills', headerName: 'Skills', flex: 1.2, minWidth: 160 },
    { field: 'phone', headerName: 'Phone', width: 140 },
    { field: 'hourlyRate', headerName: 'Rate', width: 100 },
    {
      field: '__edit',
      headerName: '',
      width: 100,
      sortable: false,
      renderCell: (p) => (
        <Button size="small" onClick={() => setEditing(p.row as Technician)}>
          Edit
        </Button>
      ),
    },
  ];

  return (
    <>
      <PageHeader title="Technicians" subtitle="Mechanic profiles and skills" />
      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : (
        <Card>
          <DataGrid
            autoHeight
            rows={data ?? []}
            columns={columns}
            getRowId={(r) => r.userId}
            pageSizeOptions={[10, 25]}
            initialState={{ pagination: { paginationModel: { pageSize: 10 } } }}
            disableRowSelectionOnClick
          />
        </Card>
      )}
      {editing && (
        <ProfileDialog
          tech={editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            reload();
          }}
        />
      )}
    </>
  );
}

function ProfileDialog({
  tech,
  onClose,
  onSaved,
}: {
  tech: Technician;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [form, setForm] = useState({
    specialization: tech.specialization ?? '',
    skills: tech.skills ?? '',
    certifications: tech.certifications ?? '',
    phone: tech.phone ?? '',
    hourlyRate: tech.hourlyRate?.toString() ?? '',
    bio: tech.bio ?? '',
  });
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const set = (k: string, v: string) => setForm((f) => ({ ...f, [k]: v }));

  const save = async () => {
    setBusy(true);
    setErr(null);
    try {
      await api.put(`/api/technicians/${tech.userId}/profile`, {
        ...form,
        hourlyRate: form.hourlyRate ? Number(form.hourlyRate) : null,
      });
      onSaved();
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="sm" fullWidth>
      <DialogTitle>Profile — {tech.fullName}</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <TextField label="Specialization" value={form.specialization} onChange={(e) => set('specialization', e.target.value)} />
          <TextField label="Skills (comma-separated)" value={form.skills} onChange={(e) => set('skills', e.target.value)} />
          <TextField label="Certifications" value={form.certifications} onChange={(e) => set('certifications', e.target.value)} />
          <TextField label="Phone" value={form.phone} onChange={(e) => set('phone', e.target.value)} />
          <TextField label="Hourly rate" type="number" value={form.hourlyRate} onChange={(e) => set('hourlyRate', e.target.value)} />
          <TextField label="Bio" multiline minRows={3} value={form.bio} onChange={(e) => set('bio', e.target.value)} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={save} disabled={busy}>
          Save
        </Button>
      </DialogActions>
    </Dialog>
  );
}
