package zw.co.clins.dto;

import zw.co.clins.entity.Branch;

public record BranchResponse(
        Long id,
        String name,
        String code,
        String address,
        String phone,
        String email,
        Long managerUserId,
        boolean active,
        long staffCount,
        long openWorkOrders) {

    public static BranchResponse from(Branch b, long staffCount, long openWorkOrders) {
        return new BranchResponse(b.getId(), b.getName(), b.getCode(), b.getAddress(), b.getPhone(),
                b.getEmail(), b.getManagerUserId(), b.isActive(), staffCount, openWorkOrders);
    }
}
