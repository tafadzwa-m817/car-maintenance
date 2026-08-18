import { Button, Card } from '@mui/material';
import { DataGrid, type GridColDef } from '@mui/x-data-grid';
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import { dateTime } from '../format';
import type { GpsPing } from '../types';

export default function GpsPage() {
  const { data, loading, error } = useFetch<GpsPing[]>(
    () => api.get('/api/gps/latest').then((r) => r.data),
    [],
  );

  const columns: GridColDef[] = [
    { field: 'vehicleId', headerName: 'Vehicle', width: 100 },
    { field: 'latitude', headerName: 'Latitude', width: 130 },
    { field: 'longitude', headerName: 'Longitude', width: 130 },
    { field: 'speedKph', headerName: 'Speed (km/h)', width: 130 },
    { field: 'heading', headerName: 'Heading', width: 110 },
    { field: 'recordedAt', headerName: 'Recorded', width: 200, renderCell: (p) => <>{dateTime(p.value as string)}</> },
    {
      field: '__map',
      headerName: 'Map',
      width: 110,
      sortable: false,
      renderCell: (p) => (
        <Button
          size="small"
          href={`https://www.google.com/maps?q=${p.row.latitude},${p.row.longitude}`}
          target="_blank"
          rel="noreferrer"
        >
          Open
        </Button>
      ),
    },
  ];

  return (
    <>
      <PageHeader
        title="GPS Tracking"
        subtitle="Last known position per vehicle. Devices POST pings to /api/gps/pings."
      />
      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : (
        <Card>
          <DataGrid
            autoHeight
            rows={data ?? []}
            columns={columns}
            getRowId={(r) => r.id}
            pageSizeOptions={[10, 25, 50]}
            initialState={{ pagination: { paginationModel: { pageSize: 10 } } }}
            disableRowSelectionOnClick
          />
        </Card>
      )}
    </>
  );
}
