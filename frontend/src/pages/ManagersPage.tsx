import { PageHeader } from '../components/StateViews';
import UserAdminTable from '../components/UserAdminTable';

export default function ManagersPage() {
  return (
    <>
      <PageHeader title="Manage Managers" subtitle="Users holding the MANAGER role" />
      <UserAdminTable url="/api/users/managers" />
    </>
  );
}
