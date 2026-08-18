import { PageHeader } from '../components/StateViews';
import UserAdminTable from '../components/UserAdminTable';

export default function UsersPage() {
  return (
    <>
      <PageHeader title="Manage Users" subtitle="All accounts — roles and access" />
      <UserAdminTable url="/api/users" />
    </>
  );
}
