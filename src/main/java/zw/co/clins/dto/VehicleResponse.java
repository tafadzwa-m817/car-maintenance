package zw.co.clins.dto;

import zw.co.clins.entity.Vehicle;

public record VehicleResponse(
        Long id,
        String make,
        String model,
        int year,
        String licensePlate,
        String vin,
        Integer mileage,
        Long ownerId,
        String ownerName) {

    public static VehicleResponse from(Vehicle v) {
        return new VehicleResponse(
                v.getId(),
                v.getMake(),
                v.getModel(),
                v.getYear(),
                v.getLicensePlate(),
                v.getVin(),
                v.getMileage(),
                v.getOwner().getId(),
                v.getOwner().getFullName());
    }
}
