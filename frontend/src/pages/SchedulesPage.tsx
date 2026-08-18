import { Button } from '@mui/material';
import PlayArrowIcon from '@mui/icons-material/PlayArrow';
import { api, errorMessage } from '../api/client';
import { crud } from '../api/resource';
import CrudPage from '../components/CrudPage';
import { dateOnly } from '../format';
import type { MaintenanceSchedule } from '../types';

const resource = crud<MaintenanceSchedule>('/api/maintenance-schedules');

function RunDueButton() {
  const run = async () => {
    try {
      const { data } = await api.post<unknown[]>('/api/maintenance-schedules/run-due');
      alert(`Generated ${data.length} work order(s).`);
      window.location.reload();
    } catch (e) {
      alert(errorMessage(e));
    }
  };
  return (
    <Button variant="outlined" startIcon={<PlayArrowIcon />} onClick={run}>
      Run due
    </Button>
  );
}

export default function SchedulesPage() {
  return (
    <CrudPage
      title="Maintenance Schedule"
      subtitle="Preventive plans by time / mileage / run-hours"
      toolbarExtra={<RunDueButton />}
      fetchAll={() => api.get('/api/maintenance-schedules').then((r) => r.data)}
      create={resource.create}
      update={resource.update}
      remove={resource.remove}
      fields={[
        { name: 'id', label: 'ID', width: 70, inForm: false },
        { name: 'name', label: 'Name', required: true },
        { name: 'vehicleId', label: 'Vehicle id', type: 'number', width: 100 },
        { name: 'equipmentId', label: 'Equipment id', type: 'number', width: 110 },
        {
          name: 'trigger',
          label: 'Trigger',
          type: 'select',
          width: 120,
          options: [
            { label: 'Time (days)', value: 'TIME' },
            { label: 'Mileage', value: 'MILEAGE' },
            { label: 'Run hours', value: 'RUN_HOURS' },
          ],
        },
        { name: 'intervalValue', label: 'Interval', type: 'number', width: 100, required: true },
        { name: 'taskDescription', label: 'Task', type: 'multiline', flex: 1.4 },
        { name: 'active', label: 'Active', type: 'checkbox', width: 90 },
        {
          name: 'lastServiceDate',
          label: 'Last service',
          width: 130,
          inForm: false,
          format: (v) => <>{dateOnly(v as string)}</>,
        },
      ]}
    />
  );
}
