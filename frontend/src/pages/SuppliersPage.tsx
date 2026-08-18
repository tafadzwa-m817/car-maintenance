import { api } from '../api/client';
import { crud } from '../api/resource';
import CrudPage from '../components/CrudPage';
import { useAuth } from '../auth/AuthContext';
import StatusChip from '../components/StatusChip';
import type { Supplier } from '../types';

const resource = crud<Supplier>('/api/suppliers');

export default function SuppliersPage() {
  const { hasRole } = useAuth();

  return (
    <CrudPage
      title="Suppliers"
      subtitle="Vendors that spare parts are purchased from"
      fetchAll={() => api.get('/api/suppliers').then((r) => r.data)}
      create={resource.create}
      update={resource.update}
      remove={hasRole('ADMIN') ? resource.remove : undefined}
      fields={[
        { name: 'id', label: 'ID', width: 70, inForm: false },
        { name: 'name', label: 'Name', required: true, flex: 1.4 },
        { name: 'contactName', label: 'Contact' },
        { name: 'email', label: 'Email', flex: 1.2 },
        { name: 'phone', label: 'Phone', width: 150 },
        { name: 'paymentTerms', label: 'Terms', width: 130 },
        { name: 'leadTimeDays', label: 'Lead time (days)', type: 'number', width: 140 },
        {
          name: 'active',
          label: 'Status',
          type: 'checkbox',
          width: 110,
          format: (v) => <StatusChip value={v ? 'OPERATIONAL' : 'RETIRED'} />,
        },
        { name: 'address', label: 'Address', type: 'multiline', inTable: false },
        { name: 'notes', label: 'Notes', type: 'multiline', inTable: false },
      ]}
    />
  );
}
