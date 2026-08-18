import { useState } from 'react';
import {
  Button,
  Card,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import AddIcon from '@mui/icons-material/Add';
import DeleteIcon from '@mui/icons-material/Delete';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import StatusChip from '../components/StatusChip';
import type { InspectionTemplate, SparePart } from '../types';

interface DraftCheck {
  section: string;
  label: string;
  suggestedSparePartId: number | '';
  suggestedLabourHours: string;
}

/**
 * The checklists technicians work through on a job. Each check can name the part
 * and labour to quote when it fails, which is what lets a completed job card turn
 * itself into a priced quotation.
 */
export default function InspectionTemplatesPage() {
  const { data, loading, error, reload } = useFetch<InspectionTemplate[]>(
    () => api.get('/api/inspections/templates').then((r) => r.data),
    [],
  );
  const [editing, setEditing] = useState<InspectionTemplate | null>(null);
  const [creating, setCreating] = useState(false);

  const columns: GridColDef[] = [
    { field: 'name', headerName: 'Name', flex: 1, minWidth: 220 },
    { field: 'description', headerName: 'Description', flex: 1.4, minWidth: 220 },
    {
      field: 'items',
      headerName: 'Checks',
      width: 100,
      valueGetter: (_value, row) => (row as InspectionTemplate).items.length,
    },
    {
      field: 'active',
      headerName: 'Status',
      width: 110,
      renderCell: (p) => <StatusChip value={p.value ? 'OPERATIONAL' : 'RETIRED'} />,
    },
    {
      field: '__actions',
      headerName: 'Actions',
      width: 120,
      sortable: false,
      renderCell: (p) => (
        <Button size="small" onClick={() => setEditing(p.row as InspectionTemplate)}>
          Edit
        </Button>
      ),
    },
  ];

  return (
    <>
      <PageHeader
        title="Inspection Templates"
        subtitle="The multi-point checklists behind every job card"
        action={
          <Button variant="contained" startIcon={<AddIcon />} onClick={() => setCreating(true)}>
            New template
          </Button>
        }
      />
      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : (
        <Card>
          <DataGrid
            autoHeight
            rows={data ?? []}
            columns={columns}
            pageSizeOptions={[10, 25]}
            initialState={{ pagination: { paginationModel: { pageSize: 10 } } }}
            disableRowSelectionOnClick
          />
        </Card>
      )}

      {(creating || editing) && (
        <TemplateDialog
          existing={editing}
          onClose={() => {
            setCreating(false);
            setEditing(null);
          }}
          onDone={() => {
            setCreating(false);
            setEditing(null);
            reload();
          }}
        />
      )}
    </>
  );
}

function TemplateDialog({
  existing,
  onClose,
  onDone,
}: {
  existing: InspectionTemplate | null;
  onClose: () => void;
  onDone: () => void;
}) {
  const { data: parts } = useFetch<SparePart[]>(
    () => api.get('/api/spare-parts').then((r) => r.data),
    [],
  );

  const [name, setName] = useState(existing?.name ?? '');
  const [description, setDescription] = useState(existing?.description ?? '');
  const [checks, setChecks] = useState<DraftCheck[]>(
    existing?.items.map((i) => ({
      section: i.section,
      label: i.label,
      suggestedSparePartId: i.suggestedSparePartId ?? '',
      suggestedLabourHours: i.suggestedLabourHours?.toString() ?? '',
    })) ?? [{ section: '', label: '', suggestedSparePartId: '', suggestedLabourHours: '' }],
  );
  const [err, setErr] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const setCheck = (index: number, patch: Partial<DraftCheck>) =>
    setChecks((cur) => cur.map((c, i) => (i === index ? { ...c, ...patch } : c)));

  const save = async () => {
    setBusy(true);
    setErr(null);
    try {
      const payload = {
        name,
        description: description || null,
        items: checks
          .filter((c) => c.section && c.label)
          .map((c) => ({
            section: c.section,
            label: c.label,
            suggestedSparePartId: c.suggestedSparePartId === '' ? null : Number(c.suggestedSparePartId),
            suggestedLabourHours: c.suggestedLabourHours ? Number(c.suggestedLabourHours) : null,
          })),
      };
      if (existing) {
        await api.put(`/api/inspections/templates/${existing.id}`, payload);
      } else {
        await api.post('/api/inspections/templates', payload);
      }
      onDone();
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Dialog open onClose={onClose} maxWidth="lg" fullWidth>
      <DialogTitle>{existing ? `Edit ${existing.name}` : 'New inspection template'}</DialogTitle>
      <DialogContent>
        {err && <ErrorAlert error={err} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <TextField label="Name" value={name} onChange={(e) => setName(e.target.value)} />
          <TextField
            label="Description"
            multiline
            minRows={2}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
          />

          <Typography variant="subtitle2">
            Checks — the part and labour below are what get quoted when a check fails
          </Typography>
          {checks.map((check, i) => (
            <Stack key={i} direction="row" spacing={1} alignItems="center">
              <TextField
                label="Section"
                sx={{ width: 160 }}
                value={check.section}
                onChange={(e) => setCheck(i, { section: e.target.value })}
              />
              <TextField
                label="Check"
                fullWidth
                value={check.label}
                onChange={(e) => setCheck(i, { label: e.target.value })}
              />
              <TextField
                select
                label="Suggested part"
                sx={{ width: 220 }}
                value={check.suggestedSparePartId}
                onChange={(e) => setCheck(i, { suggestedSparePartId: Number(e.target.value) })}
              >
                <MenuItem value="">None</MenuItem>
                {(parts ?? []).map((p) => (
                  <MenuItem key={p.id} value={p.id}>
                    {p.name}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                label="Labour h"
                type="number"
                sx={{ width: 110 }}
                value={check.suggestedLabourHours}
                onChange={(e) => setCheck(i, { suggestedLabourHours: e.target.value })}
              />
              <IconButton color="error" onClick={() => setChecks((cur) => cur.filter((_, idx) => idx !== i))}>
                <DeleteIcon />
              </IconButton>
            </Stack>
          ))}
          <Button
            startIcon={<AddIcon />}
            onClick={() =>
              setChecks((cur) => [
                ...cur,
                {
                  section: cur[cur.length - 1]?.section ?? '',
                  label: '',
                  suggestedSparePartId: '',
                  suggestedLabourHours: '',
                },
              ])
            }
          >
            Add check
          </Button>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={save} disabled={busy || !name}>
          Save
        </Button>
      </DialogActions>
    </Dialog>
  );
}
