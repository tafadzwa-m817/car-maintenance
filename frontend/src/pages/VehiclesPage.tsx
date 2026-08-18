import { Button, Tooltip } from '@mui/material';
import HistoryIcon from '@mui/icons-material/History';
import { useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import { crud } from '../api/resource';
import CrudPage from '../components/CrudPage';
import { useAuth } from '../auth/AuthContext';
import type { Vehicle } from '../types';

const resource = crud<Vehicle>('/api/vehicles');

export default function VehiclesPage() {
  const { hasRole } = useAuth();
  const navigate = useNavigate();
  const canWrite = hasRole('CUSTOMER', 'ADMIN', 'MANAGER');

  return (
    <CrudPage
      title="Vehicles"
      subtitle="Customer vehicles in the system"
      canWrite={canWrite}
      fetchAll={() => api.get('/api/vehicles').then((r) => r.data)}
      create={resource.create}
      update={resource.update}
      remove={hasRole('CUSTOMER', 'ADMIN') ? resource.remove : undefined}
      rowActions={(row) => (
        <Tooltip title="Service history">
          <Button
            size="small"
            startIcon={<HistoryIcon />}
            onClick={() => navigate(`/vehicle-history?vehicleId=${row.id}`)}
          >
            History
          </Button>
        </Tooltip>
      )}
      fields={[
        { name: 'id', label: 'ID', width: 70, inForm: false },
        { name: 'make', label: 'Make', required: true },
        { name: 'model', label: 'Model', required: true },
        { name: 'year', label: 'Year', type: 'number', width: 90, required: true },
        { name: 'licensePlate', label: 'Plate', required: true, width: 130 },
        { name: 'vin', label: 'VIN' },
        { name: 'mileage', label: 'Mileage', type: 'number', width: 110 },
        { name: 'ownerName', label: 'Owner', inForm: false, width: 150 },
      ]}
    />
  );
}
