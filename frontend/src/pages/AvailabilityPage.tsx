import { api } from '../api/client';
import { crud } from '../api/resource';
import CrudPage from '../components/CrudPage';
import type { Availability } from '../types';

const resource = crud<Availability>('/api/availability');

export default function AvailabilityPage() {
  return (
    <CrudPage
      title="Availability"
      subtitle="Technician shifts, on-call and time-off. Times use HH:mm (24h)."
      fetchAll={() => api.get('/api/availability').then((r) => r.data)}
      create={resource.create}
      update={resource.update}
      remove={resource.remove}
      fields={[
        { name: 'id', label: 'ID', width: 70, inForm: false },
        { name: 'technicianUserId', label: 'Technician user id', type: 'number' },
        { name: 'date', label: 'Date', type: 'date', width: 130 },
        { name: 'startTime', label: 'Start (HH:mm)', width: 120 },
        { name: 'endTime', label: 'End (HH:mm)', width: 120 },
        {
          name: 'status',
          label: 'Status',
          type: 'select',
          options: [
            { label: 'Available', value: 'AVAILABLE' },
            { label: 'Unavailable', value: 'UNAVAILABLE' },
            { label: 'Time off', value: 'TIME_OFF' },
            { label: 'On call', value: 'ON_CALL' },
          ],
        },
        { name: 'note', label: 'Note', type: 'multiline', flex: 1.5 },
      ]}
    />
  );
}
