package com.sample.reliefLink.partner.dto;


import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class PartnerUpdateDTO {

    @Size(min = 1, max = 150)
    @Pattern(regexp = ".*\\S.*")
    private String name;

    @Size(min = 1, max = 100)
    @Pattern(regexp = ".*\\S.*")
    private String contactPerson;

    @Pattern(
        regexp = "^[0-9]{10}$",
        message = "Phone number must contain 10 digits"
    )
    private String phone;

    @Size(min = 1, max = 150)
    @Pattern(regexp = ".*\\S.*")
    private String serviceArea;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getContactPerson() {
        return contactPerson;
    }

    public void setContactPerson(String contactPerson) {
        this.contactPerson = contactPerson;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getServiceArea() {
        return serviceArea;
    }

    public void setServiceArea(String serviceArea) {
        this.serviceArea = serviceArea;
    }
}
