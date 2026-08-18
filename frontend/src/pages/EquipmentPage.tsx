import { api } from '../api/client';
import { crud } from '../api/resource';
import CrudPage from '../components/CrudPage';
import StatusChip from '../components/StatusChip';
import { useAuth } from '../auth/AuthContext';
import { dateOnly } from '../format';
import type { Equipment } from '../types';

const resource = crud<Equipment>('/api/equipment');

export default function EquipmentPage() {
  const { hasRole } = useAuth();
  const canWrite = hasRole('ADMIN', 'MANAGER');

  return (
    <CrudPage
      title="Equipment"
      subtitle="Non-vehicle maintainable assets"
      canWrite={canWrite}
      fetchAll={() => api.get('/api/equipment').then((r) => r.data)}
      create={resource.create}
      update={resource.update}
      remove={hasRole('ADMIN') ? resource.remove : undefined}
      fields={[
        { name: 'id', label: 'ID', width: 70, inForm: false },
        { name: 'name', label: 'Name', required: true },
        { name: 'category', label: 'Category', width: 130 },
        { name: 'serialNumber', label: 'Serial #' },
        { name: 'manufacturer', label: 'Manufacturer' },
        { name: 'model', label: 'Model' },
        {
          name: 'status',
          label: 'Status',
          type: 'select',
          width: 150,
          options: [
            { label: 'Operational', value: 'OPERATIONAL' },
            { label: 'Under maintenance', value: 'UNDER_MAINTENANCE' },
            { label: 'Out of service', value: 'OUT_OF_SERVICE' },
            { label: 'Retired', value: 'RETIRED' },
          ],
          format: (v) => <StatusChip value={v as string} />,
        },
        { name: 'location', label: 'Location' },
        { name: 'purchaseDate', label: 'Purchased', type: 'date', width: 130, format: (v) => <>{dateOnly(v as string)}</> },
        { name: 'runHours', label: 'Run hours', type: 'number', width: 110 },
        { name: 'notes', label: 'Notes', type: 'multiline', inTable: false },
      ]}
    />
  );
}
