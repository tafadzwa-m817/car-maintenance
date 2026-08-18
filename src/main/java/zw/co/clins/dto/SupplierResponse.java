package zw.co.clins.dto;

import zw.co.clins.entity.Supplier;

public record SupplierResponse(
        Long id,
        String name,
        String contactName,
        String email,
        String phone,
        String address,
        String paymentTerms,
        Integer leadTimeDays,
        String notes,
        boolean active) {

    public static SupplierResponse from(Supplier s) {
        return new SupplierResponse(s.getId(), s.getName(), s.getContactName(), s.getEmail(),
                s.getPhone(), s.getAddress(), s.getPaymentTerms(), s.getLeadTimeDays(),
                s.getNotes(), s.isActive());
    }
}
