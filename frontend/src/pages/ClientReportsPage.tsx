import { useState } from 'react';
import {
  Button,
  Card,
  CardContent,
  Grid,
  List,
  ListItem,
  ListItemText,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { api, errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { PageHeader, ErrorAlert } from '../components/StateViews';
import StatCard from '../components/StatCard';
import StatusChip from '../components/StatusChip';
import { money } from '../format';
import type { ClientReport } from '../types';

export default function ClientReportsPage() {
  const { hasRole } = useAuth();
  const isStaff = hasRole('ADMIN', 'MANAGER');
  const [report, setReport] = useState<ClientReport | null>(null);
  const [customerId, setCustomerId] = useState('');
  const [err, setErr] = useState<string | null>(null);

  const load = async (url: string) => {
    setErr(null);
    try {
      const { data } = await api.get<ClientReport>(url);
      setReport(data);
    } catch (e) {
      setErr(errorMessage(e));
    }
  };

  return (
    <>
      <PageHeader
        title="Client Reports"
        subtitle="Customer account summary"
        action={
          <Stack direction="row" spacing={1}>
            <Button variant="outlined" onClick={() => load('/api/client-reports/me')}>
              My report
            </Button>
            {isStaff && (
              <>
                <TextField
                  size="small"
                  label="Customer id"
                  value={customerId}
                  onChange={(e) => setCustomerId(e.target.value)}
                />
                <Button
                  variant="contained"
                  disabled={!customerId}
                  onClick={() => load(`/api/client-reports/${customerId}`)}
                >
                  Load
                </Button>
              </>
            )}
          </Stack>
        }
      />
      {err && <ErrorAlert error={err} />}
      {report && (
        <Grid container spacing={2}>
          <Grid item xs={12}>
            <Typography variant="h6">{report.customerName}</Typography>
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Vehicles" value={report.vehicleCount} />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Open work orders" value={report.workOrdersOpen} />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Completed" value={report.workOrdersCompleted} />
          </Grid>
          <Grid item xs={6} md={3}>
            <StatCard label="Outstanding" value={money(report.outstandingInvoiceTotal)} color="warning.main" />
          </Grid>
          <Grid item xs={12}>
            <Card>
              <CardContent>
                <Typography variant="h6" gutterBottom>
                  Recent work orders
                </Typography>
                <List>
                  {report.recentWorkOrders.length === 0 && (
                    <ListItem>
                      <ListItemText primary="None" />
                    </ListItem>
                  )}
                  {report.recentWorkOrders.map((w) => (
                    <ListItem key={w.id} divider>
                      <ListItemText primary={`${w.assetLabel} — ${w.description}`} />
                      <StatusChip value={w.status} />
                    </ListItem>
                  ))}
                </List>
              </CardContent>
            </Card>
          </Grid>
        </Grid>
      )}
    </>
  );
}
