import { useState } from 'react';
import {
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Divider,
  MenuItem,
  Stack,
  TextField,
  ToggleButton,
  ToggleButtonGroup,
  Typography,
} from '@mui/material';
import { api, errorMessage } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { Loading, ErrorAlert } from './StateViews';
import { dateTime } from '../format';
import type { Inspection, InspectionOutcome, InspectionTemplate } from '../types';

const OUTCOMES: { value: InspectionOutcome; label: string; color: 'success' | 'warning' | 'error' | 'standard' }[] = [
  { value: 'PASS', label: 'Pass', color: 'success' },
  { value: 'ATTENTION', label: 'Advisory', color: 'warning' },
  { value: 'FAIL', label: 'Fail', color: 'error' },
  { value: 'NOT_APPLICABLE', label: 'N/A', color: 'standard' },
];

/**
 * The digital job card on a work order: run a checklist, mark each check, then
 * turn everything flagged into a quotation for the customer.
 */
export default function JobCardPanel({ workOrderId }: { workOrderId: number }) {
  const { data, loading, error, reload } = useFetch<Inspection[]>(
    () => api.get('/api/inspections', { params: { workOrderId } }).then((r) => r.data),
    [workOrderId],
  );
  const { data: templates } = useFetch<InspectionTemplate[]>(
    () => api.get('/api/inspections/templates', { params: { activeOnly: true } }).then((r) => r.data),
    [],
  );

  const [templateId, setTemplateId] = useState<number | ''>('');
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);

  const act = async (fn: () => Promise<unknown>) => {
    setBusy(true);
    setActionError(null);
    try {
      await fn();
      reload();
    } catch (e) {
      setActionError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <Card variant="outlined">
      <CardContent>
        <Stack direction="row" alignItems="center" justifyContent="space-between" sx={{ mb: 1 }}>
          <Typography variant="subtitle1">Job cards</Typography>
          <Stack direction="row" spacing={1}>
            <TextField
              select
              size="small"
              label="Checklist"
              sx={{ minWidth: 220 }}
              value={templateId}
              onChange={(e) => setTemplateId(Number(e.target.value))}
            >
              {(templates ?? []).map((t) => (
                <MenuItem key={t.id} value={t.id}>
                  {t.name}
                </MenuItem>
              ))}
            </TextField>
            <Button
              size="small"
              variant="outlined"
              disabled={!templateId || busy}
              onClick={() => act(() => api.post('/api/inspections', { workOrderId, templateId }))}
            >
              Start
            </Button>
          </Stack>
        </Stack>

        {actionError && <ErrorAlert error={actionError} />}
        {error && <ErrorAlert error={error} />}

        {loading ? (
          <Loading label="Loading job cards…" />
        ) : (data ?? []).length === 0 ? (
          <Typography variant="body2" color="text.secondary">
            No inspection has been run on this work order yet.
          </Typography>
        ) : (
          <Stack spacing={2}>
            {(data ?? []).map((inspection) => (
              <JobCard key={inspection.id} inspection={inspection} onChanged={reload} />
            ))}
          </Stack>
        )}
      </CardContent>
    </Card>
  );
}

function JobCard({ inspection, onChanged }: { inspection: Inspection; onChanged: () => void }) {
  const [outcomes, setOutcomes] = useState<Record<number, InspectionOutcome>>(
    Object.fromEntries(inspection.results.map((r) => [r.id, r.outcome])),
  );
  const [notes, setNotes] = useState<Record<number, string>>(
    Object.fromEntries(inspection.results.map((r) => [r.id, r.note ?? ''])),
  );
  const [summary, setSummary] = useState(inspection.summary ?? '');
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState<string | null>(null);

  const editable = inspection.status === 'IN_PROGRESS';

  const run = async (fn: () => Promise<unknown>) => {
    setBusy(true);
    setErr(null);
    try {
      await fn();
      onChanged();
    } catch (e) {
      setErr(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  const save = () =>
    run(() =>
      api.put(`/api/inspections/${inspection.id}/results`, {
        summary: summary || null,
        results: inspection.results.map((r) => ({
          resultId: r.id,
          outcome: outcomes[r.id],
          note: notes[r.id] || null,
          recommendedAction: r.recommendedAction ?? null,
          suggestedLabourHours: r.suggestedLabourHours ?? null,
        })),
      }),
    );

  // Group by section so the card reads like the printed sheet it replaces.
  const sections = inspection.results.reduce<Record<string, typeof inspection.results>>((acc, result) => {
    (acc[result.section] ??= []).push(result);
    return acc;
  }, {});

  return (
    <Card variant="outlined" sx={{ bgcolor: 'action.hover' }}>
      <CardContent>
        <Stack direction="row" alignItems="center" justifyContent="space-between" flexWrap="wrap" gap={1}>
          <Box>
            <Typography variant="subtitle2">{inspection.templateName}</Typography>
            <Typography variant="caption" color="text.secondary">
              {inspection.performedByName} · {dateTime(inspection.createdAt)}
              {inspection.mileage != null && ` · ${inspection.mileage.toLocaleString()} km`}
            </Typography>
          </Box>
          <Stack direction="row" spacing={0.5}>
            <Chip size="small" color="success" label={`${inspection.passCount} pass`} />
            <Chip size="small" color="warning" label={`${inspection.attentionCount} advisory`} />
            <Chip size="small" color="error" label={`${inspection.failCount} fail`} />
          </Stack>
        </Stack>

        {err && <ErrorAlert error={err} />}

        <Divider sx={{ my: 1.5 }} />

        {Object.entries(sections).map(([section, results]) => (
          <Box key={section} sx={{ mb: 2 }}>
            <Typography variant="overline" color="text.secondary">
              {section}
            </Typography>
            <Stack spacing={1}>
              {results.map((result) => (
                <Stack key={result.id} direction="row" spacing={1} alignItems="center" flexWrap="wrap">
                  <Typography variant="body2" sx={{ flex: 1, minWidth: 200 }}>
                    {result.label}
                  </Typography>
                  <ToggleButtonGroup
                    size="small"
                    exclusive
                    disabled={!editable}
                    value={outcomes[result.id]}
                    onChange={(_e, value) => {
                      if (value) setOutcomes((cur) => ({ ...cur, [result.id]: value }));
                    }}
                  >
                    {OUTCOMES.map((o) => (
                      <ToggleButton key={o.value} value={o.value}>
                        {o.label}
                      </ToggleButton>
                    ))}
                  </ToggleButtonGroup>
                  <TextField
                    size="small"
                    placeholder="Note"
                    sx={{ width: 200 }}
                    disabled={!editable}
                    value={notes[result.id] ?? ''}
                    onChange={(e) => setNotes((cur) => ({ ...cur, [result.id]: e.target.value }))}
                  />
                </Stack>
              ))}
            </Stack>
          </Box>
        ))}

        <TextField
          fullWidth
          size="small"
          label="Summary for the customer"
          multiline
          minRows={2}
          disabled={!editable}
          value={summary}
          onChange={(e) => setSummary(e.target.value)}
          sx={{ mb: 1 }}
        />

        <Stack direction="row" spacing={1}>
          {editable && (
            <>
              <Button size="small" variant="outlined" disabled={busy} onClick={save}>
                Save
              </Button>
              <Button
                size="small"
                variant="contained"
                disabled={busy}
                onClick={() => run(async () => {
                  await save();
                  await api.post(`/api/inspections/${inspection.id}/complete`);
                })}
              >
                Complete
              </Button>
            </>
          )}
          {inspection.status === 'COMPLETED' &&
            inspection.attentionCount + inspection.failCount > 0 && (
              <Button
                size="small"
                variant="contained"
                color="secondary"
                disabled={busy}
                onClick={() => run(() => api.post(`/api/inspections/${inspection.id}/quote`))}
              >
                Quote the {inspection.attentionCount + inspection.failCount} advisory item(s)
              </Button>
            )}
        </Stack>
      </CardContent>
    </Card>
  );
}
