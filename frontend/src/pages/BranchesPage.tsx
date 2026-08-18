import { api } from '../api/client';
import { crud } from '../api/resource';
import CrudPage from '../components/CrudPage';
import { useAuth } from '../auth/AuthContext';
import StatusChip from '../components/StatusChip';
import type { Branch } from '../types';

const resource = crud<Branch>('/api/branches');

export default function BranchesPage() {
  const { hasRole } = useAuth();
  const isAdmin = hasRole('ADMIN');

  return (
    <CrudPage
      title="Branches"
      subtitle="Workshop locations. Staff have a home branch; work orders belong to one."
      canWrite={isAdmin}
      fetchAll={() => api.get('/api/branches').then((r) => r.data)}
      create={isAdmin ? resource.create : undefined}
      update={isAdmin ? resource.update : undefined}
      remove={isAdmin ? resource.remove : undefined}
      fields={[
        { name: 'id', label: 'ID', width: 70, inForm: false },
        { name: 'name', label: 'Name', required: true, flex: 1.2 },
        { name: 'code', label: 'Code', width: 100 },
        { name: 'phone', label: 'Phone', width: 150 },
        { name: 'email', label: 'Email', flex: 1 },
        { name: 'managerUserId', label: 'Manager user id', type: 'number', width: 150 },
        { name: 'staffCount', label: 'Staff', type: 'number', width: 90, inForm: false },
        { name: 'openWorkOrders', label: 'Open WOs', type: 'number', width: 110, inForm: false },
        {
          name: 'active',
          label: 'Status',
          type: 'checkbox',
          width: 110,
          format: (v) => <StatusChip value={v ? 'OPERATIONAL' : 'RETIRED'} />,
        },
        { name: 'address', label: 'Address', type: 'multiline', inTable: false },
      ]}
    />
  );
}
