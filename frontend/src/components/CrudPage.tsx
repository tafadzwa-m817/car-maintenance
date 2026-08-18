import { useState, type ReactNode } from 'react';
import {
  Box,
  Button,
  Checkbox,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  IconButton,
  MenuItem,
  Stack,
  TextField,
  Tooltip,
} from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import AddIcon from '@mui/icons-material/Add';
import EditIcon from '@mui/icons-material/Edit';
import DeleteIcon from '@mui/icons-material/Delete';
import { PageHeader, Loading, ErrorAlert } from './StateViews';
import { useFetch } from '../hooks/useFetch';
import { errorMessage } from '../api/client';

export interface CrudField {
  name: string;
  label: string;
  type?: 'text' | 'number' | 'date' | 'select' | 'checkbox' | 'multiline';
  options?: { label: string; value: string | number }[];
  required?: boolean;
  inTable?: boolean;
  inForm?: boolean;
  width?: number;
  flex?: number;
  format?: (value: unknown, row: Record<string, unknown>) => ReactNode;
}

export interface CrudConfig {
  title: string;
  subtitle?: string;
  fields: CrudField[];
  fetchAll: () => Promise<Record<string, unknown>[]>;
  create?: (values: Record<string, unknown>) => Promise<unknown>;
  update?: (id: string | number, values: Record<string, unknown>) => Promise<unknown>;
  remove?: (id: string | number) => Promise<unknown>;
  idField?: string;
  canWrite?: boolean;
  rowActions?: (row: Record<string, unknown>, reload: () => void) => ReactNode;
  toolbarExtra?: ReactNode;
}

export default function CrudPage(config: CrudConfig) {
  const idField = config.idField ?? 'id';
  const { data, loading, error, reload } = useFetch(config.fetchAll, []);
  const [open, setOpen] = useState(false);
  const [editing, setEditing] = useState<Record<string, unknown> | null>(null);
  const [values, setValues] = useState<Record<string, unknown>>({});
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const canWrite = config.canWrite ?? true;

  const openCreate = () => {
    setEditing(null);
    setValues({});
    setFormError(null);
    setOpen(true);
  };

  const openEdit = (row: Record<string, unknown>) => {
    setEditing(row);
    setValues({ ...row });
    setFormError(null);
    setOpen(true);
  };

  const handleDelete = async (row: Record<string, unknown>) => {
    if (!config.remove) return;
    if (!window.confirm('Delete this record?')) return;
    try {
      await config.remove(row[idField] as string | number);
      reload();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const submit = async () => {
    setSaving(true);
    setFormError(null);
    try {
      if (editing && config.update) {
        await config.update(editing[idField] as string | number, values);
      } else if (config.create) {
        await config.create(values);
      }
      setOpen(false);
      reload();
    } catch (e) {
      setFormError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  const columns: GridColDef[] = config.fields
    .filter((f) => f.inTable !== false)
    .map((f) => ({
      field: f.name,
      headerName: f.label,
      width: f.width,
      flex: f.width ? undefined : f.flex ?? 1,
      renderCell: f.format
        ? (params) => <>{f.format!(params.value, params.row as Record<string, unknown>)}</>
        : undefined,
    }));

  if (canWrite && (config.update || config.remove || config.rowActions)) {
    columns.push({
      field: '__actions',
      headerName: 'Actions',
      sortable: false,
      filterable: false,
      width: 160,
      renderCell: (params) => (
        <Stack direction="row" spacing={0.5} alignItems="center">
          {config.update && (
            <Tooltip title="Edit">
              <IconButton size="small" onClick={() => openEdit(params.row)}>
                <EditIcon fontSize="small" />
              </IconButton>
            </Tooltip>
          )}
          {config.remove && (
            <Tooltip title="Delete">
              <IconButton size="small" color="error" onClick={() => handleDelete(params.row)}>
                <DeleteIcon fontSize="small" />
              </IconButton>
            </Tooltip>
          )}
          {config.rowActions?.(params.row, reload)}
        </Stack>
      ),
    });
  }

  const formFields = config.fields.filter((f) => f.inForm !== false);

  return (
    <Box>
      <PageHeader
        title={config.title}
        subtitle={config.subtitle}
        action={
          <Stack direction="row" spacing={1}>
            {config.toolbarExtra}
            {canWrite && config.create && (
              <Button variant="contained" startIcon={<AddIcon />} onClick={openCreate}>
                New
              </Button>
            )}
          </Stack>
        }
      />

      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : (
        <div style={{ width: '100%' }}>
          <DataGrid
            autoHeight
            rows={data ?? []}
            columns={columns}
            getRowId={(row) => row[idField] as string | number}
            pageSizeOptions={[10, 25, 50]}
            initialState={{ pagination: { paginationModel: { pageSize: 10 } } }}
            disableRowSelectionOnClick
          />
        </div>
      )}

      <Dialog open={open} onClose={() => setOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle>{editing ? `Edit ${config.title}` : `New ${config.title}`}</DialogTitle>
        <DialogContent>
          {formError && <ErrorAlert error={formError} />}
          <Stack spacing={2} sx={{ mt: 1 }}>
            {formFields.map((f) => {
              const value = values[f.name];
              if (f.type === 'checkbox') {
                return (
                  <FormControlLabel
                    key={f.name}
                    control={
                      <Checkbox
                        checked={Boolean(value)}
                        onChange={(e) => setValues((v) => ({ ...v, [f.name]: e.target.checked }))}
                      />
                    }
                    label={f.label}
                  />
                );
              }
              if (f.type === 'select') {
                return (
                  <TextField
                    key={f.name}
                    select
                    label={f.label}
                    required={f.required}
                    value={value ?? ''}
                    onChange={(e) => setValues((v) => ({ ...v, [f.name]: e.target.value }))}
                  >
                    {(f.options ?? []).map((o) => (
                      <MenuItem key={String(o.value)} value={o.value}>
                        {o.label}
                      </MenuItem>
                    ))}
                  </TextField>
                );
              }
              return (
                <TextField
                  key={f.name}
                  label={f.label}
                  required={f.required}
                  type={f.type === 'number' ? 'number' : f.type === 'date' ? 'date' : 'text'}
                  multiline={f.type === 'multiline'}
                  minRows={f.type === 'multiline' ? 3 : undefined}
                  InputLabelProps={f.type === 'date' ? { shrink: true } : undefined}
                  value={value ?? ''}
                  onChange={(e) =>
                    setValues((v) => ({
                      ...v,
                      [f.name]: f.type === 'number' ? Number(e.target.value) : e.target.value,
                    }))
                  }
                />
              );
            })}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setOpen(false)}>Cancel</Button>
          <Button variant="contained" onClick={submit} disabled={saving}>
            {saving ? 'Saving…' : 'Save'}
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}
