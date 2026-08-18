import { Chip } from '@mui/material';

type ChipColor = 'default' | 'primary' | 'secondary' | 'success' | 'error' | 'warning' | 'info';

const COLORS: Record<string, ChipColor> = {
  // job status
  REQUESTED: 'default',
  ASSIGNED: 'info',
  IN_PROGRESS: 'warning',
  COMPLETED: 'success',
  CANCELLED: 'error',
  // priority
  LOW: 'default',
  MEDIUM: 'info',
  HIGH: 'warning',
  URGENT: 'error',
  // invoice / quotation
  PAID: 'success',
  PARTIALLY_PAID: 'info',
  UNPAID: 'warning',
  DRAFT: 'default',
  SENT: 'info',
  ACCEPTED: 'success',
  REJECTED: 'error',
  CONVERTED: 'primary',
  // purchase orders
  PARTIALLY_RECEIVED: 'warning',
  RECEIVED: 'success',
  // warranty / payments
  ACTIVE: 'success',
  EXPIRED: 'default',
  LABOUR: 'primary',
  PART: 'info',
  // equipment
  OPERATIONAL: 'success',
  UNDER_MAINTENANCE: 'warning',
  OUT_OF_SERVICE: 'error',
  RETIRED: 'default',
  // alert severity
  INFO: 'info',
  WARNING: 'warning',
  CRITICAL: 'error',
};

export default function StatusChip({ value }: { value?: string | null }) {
  if (!value) return null;
  return <Chip size="small" label={value.replace(/_/g, ' ')} color={COLORS[value] ?? 'default'} />;
}
