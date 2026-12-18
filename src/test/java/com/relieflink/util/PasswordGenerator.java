package com.relieflink.util;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class PasswordGenerator {

    public static void main(String[] args) {

        BCryptPasswordEncoder encoder =
                new BCryptPasswordEncoder();

        String coordinatorPassword = "CoordTest@123";
        String volunteer1Password = "VolTest@123";
        String volunteer2Password = "VolTest@456";

        System.out.println("Coordinator Password Hash:");
        System.out.println(encoder.encode(coordinatorPassword));

        System.out.println("\nVolunteer 1 Password Hash:");
        System.out.println(encoder.encode(volunteer1Password));

        System.out.println("\nVolunteer 2 Password Hash:");
        System.out.println(encoder.encode(volunteer2Password));
    }
}