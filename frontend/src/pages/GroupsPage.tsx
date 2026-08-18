import { Button, Stack } from '@mui/material';
import { api, errorMessage } from '../api/client';
import { crud } from '../api/resource';
import CrudPage from '../components/CrudPage';
import type { WorkGroup } from '../types';

const resource = crud<WorkGroup>('/api/groups');

export default function GroupsPage() {
  return (
    <CrudPage
      title="Groups"
      subtitle="Teams / crews"
      fetchAll={() => api.get('/api/groups').then((r) => r.data)}
      create={resource.create}
      update={resource.update}
      remove={resource.remove}
      rowActions={(row, reload) => (
        <Stack direction="row" spacing={0.5}>
          <Button
            size="small"
            onClick={async () => {
              const uid = window.prompt('Add member — user id');
              if (!uid) return;
              try {
                await api.put(`/api/groups/${row.id}/members/${uid}`);
                reload();
              } catch (e) {
                alert(errorMessage(e));
              }
            }}
          >
            + Member
          </Button>
          <Button
            size="small"
            color="error"
            onClick={async () => {
              const uid = window.prompt('Remove member — user id');
              if (!uid) return;
              try {
                await api.delete(`/api/groups/${row.id}/members/${uid}`);
                reload();
              } catch (e) {
                alert(errorMessage(e));
              }
            }}
          >
            − Member
          </Button>
        </Stack>
      )}
      fields={[
        { name: 'id', label: 'ID', width: 70, inForm: false },
        { name: 'name', label: 'Name', required: true },
        { name: 'description', label: 'Description', flex: 1.5 },
        { name: 'leaderUserId', label: 'Leader user id', type: 'number', width: 130 },
        {
          name: 'memberUserIds',
          label: 'Members',
          width: 110,
          inForm: false,
          format: (v) => <>{Array.isArray(v) ? (v as number[]).length : 0}</>,
        },
      ]}
    />
  );
}
