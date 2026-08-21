package flightbookingsystem;

import java.sql.*;
import java.util.Scanner;

public class FlightBookingSystem {

    private static final String URL =
            "jdbc:mysql://localhost:3306/flight_booking";

    private static final String USER = "root";

    // CHANGE THIS to your MySQL root password
    private static final String PASSWORD = "11942176@";

    private static final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) {

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");

            System.out.println("======================================");
            System.out.println("       FLIGHT BOOKING SYSTEM");
            System.out.println("======================================");

            while (true) {

                System.out.println("\n1. View Available Flights");
                System.out.println("2. Book Ticket");
                System.out.println("3. View Booking");
                System.out.println("4. Cancel Booking");
                System.out.println("5. Exit");

                System.out.print("\nEnter your choice: ");

                int choice;

                try {
                    choice = Integer.parseInt(scanner.nextLine());
                } catch (NumberFormatException e) {
                    System.out.println("Please enter a valid number.");
                    continue;
                }

                switch (choice) {
                    case 1:
                        viewFlights();
                        break;

                    case 2:
                        bookTicket();
                        break;

                    case 3:
                        viewBooking();
                        break;

                    case 4:
                        cancelBooking();
                        break;

                    case 5:
                        System.out.println(
                                "\nThank you for using Flight Booking System.");
                        scanner.close();
                        return;

                    default:
                        System.out.println("Invalid choice.");
                }
            }

        } catch (ClassNotFoundException e) {

            System.out.println(
                    "MySQL JDBC Driver not found.");
            System.out.println(e.getMessage());

        } catch (Exception e) {

            System.out.println(
                    "Application error: " + e.getMessage());
        }
    }

    // ----------------------------------------------------
    // VIEW AVAILABLE FLIGHTS
    // ----------------------------------------------------
    private static void viewFlights() {

        String sql =
                "SELECT flight_id, flight_number, source, destination, "
                + "flight_date, available_seats, price "
                + "FROM flights "
                + "WHERE available_seats > 0 "
                + "ORDER BY flight_date";

        try (Connection con =
                     DriverManager.getConnection(URL, USER, PASSWORD);
             PreparedStatement ps =
                     con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            System.out.println("\n================ AVAILABLE FLIGHTS ================");

            System.out.printf(
                    "%-5s %-12s %-15s %-15s %-12s %-10s %-10s%n",
                    "ID",
                    "Flight",
                    "Source",
                    "Destination",
                    "Date",
                    "Seats",
                    "Price");

            System.out.println(
                    "--------------------------------------------------------------------------");

            boolean found = false;

            while (rs.next()) {

                found = true;

                System.out.printf(
                        "%-5d %-12s %-15s %-15s %-12s %-10d %.2f%n",
                        rs.getInt("flight_id"),
                        rs.getString("flight_number"),
                        rs.getString("source"),
                        rs.getString("destination"),
                        rs.getDate("flight_date"),
                        rs.getInt("available_seats"),
                        rs.getDouble("price"));
            }

            if (!found) {
                System.out.println("No flights are currently available.");
            }

        } catch (SQLException e) {

            System.out.println(
                    "Unable to retrieve flights: " + e.getMessage());
        }
    }

    // ----------------------------------------------------
    // BOOK TICKET
    // ----------------------------------------------------
    private static void bookTicket() {

        viewFlights();

        System.out.print("\nEnter Flight ID: ");

        int flightId;

        try {
            flightId = Integer.parseInt(scanner.nextLine());
        } catch (NumberFormatException e) {
            System.out.println("Invalid Flight ID.");
            return;
        }

        System.out.print("Enter Passenger Name: ");
        String passengerName = scanner.nextLine().trim();

        if (passengerName.isEmpty()) {
            System.out.println("Passenger name cannot be empty.");
            return;
        }

        System.out.print("Enter Number of Seats: ");

        int seats;

        try {
            seats = Integer.parseInt(scanner.nextLine());
        } catch (NumberFormatException e) {
            System.out.println("Invalid number of seats.");
            return;
        }

        if (seats <= 0) {
            System.out.println(
                    "Number of seats must be greater than zero.");
            return;
        }

        String checkSql =
                "SELECT available_seats, price "
                + "FROM flights "
                + "WHERE flight_id = ? "
                + "FOR UPDATE";

        String updateSql =
                "UPDATE flights "
                + "SET available_seats = available_seats - ? "
                + "WHERE flight_id = ?";

        String insertSql =
                "INSERT INTO bookings "
                + "(passenger_name, flight_id, seats_booked) "
                + "VALUES (?, ?, ?)";

        Connection con = null;

        try {

            con = DriverManager.getConnection(
                    URL, USER, PASSWORD);

            // Start transaction
            con.setAutoCommit(false);

            int availableSeats;
            double price;

            // Lock the flight row
            try (PreparedStatement ps =
                         con.prepareStatement(checkSql)) {

                ps.setInt(1, flightId);

                try (ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {

                        System.out.println("Flight not found.");
                        con.rollback();
                        return;
                    }

                    availableSeats =
                            rs.getInt("available_seats");

                    price =
                            rs.getDouble("price");
                }
            }

            // Check seat availability
            if (seats > availableSeats) {

                System.out.println(
                        "Only " + availableSeats
                        + " seat(s) are available.");

                con.rollback();
                return;
            }

            // Update available seats
            try (PreparedStatement ps =
                         con.prepareStatement(updateSql)) {

                ps.setInt(1, seats);
                ps.setInt(2, flightId);

                ps.executeUpdate();
            }

            // Insert booking
            int bookingId;

            try (PreparedStatement ps =
                         con.prepareStatement(
                                 insertSql,
                                 Statement.RETURN_GENERATED_KEYS)) {

                ps.setString(1, passengerName);
                ps.setInt(2, flightId);
                ps.setInt(3, seats);

                ps.executeUpdate();

                try (ResultSet rs =
                             ps.getGeneratedKeys()) {

                    if (rs.next()) {
                        bookingId = rs.getInt(1);
                    } else {
                        throw new SQLException(
                                "Could not generate booking ID.");
                    }
                }
            }

            // Calculate total amount
            double totalAmount = price * seats;

            // Commit transaction
            con.commit();

            System.out.println(
                    "\n======================================");
            System.out.println(
                    "       BOOKING SUCCESSFUL");
            System.out.println(
                    "======================================");

            System.out.println(
                    "Booking ID      : " + bookingId);

            System.out.println(
                    "Passenger Name  : " + passengerName);

            System.out.println(
                    "Seats Booked    : " + seats);

            System.out.printf(
                    "Total Amount    : %.2f%n",
                    totalAmount);

            System.out.println(
                    "======================================");

        } catch (SQLException e) {

            if (con != null) {

                try {
                    con.rollback();
                } catch (SQLException rollbackError) {
                    System.out.println(
                            "Rollback failed: "
                            + rollbackError.getMessage());
                }
            }

            System.out.println(
                    "Booking failed: " + e.getMessage());

        } finally {

            if (con != null) {

                try {
                    con.setAutoCommit(true);
                    con.close();
                } catch (SQLException e) {
                    System.out.println(
                            "Connection closing error: "
                            + e.getMessage());
                }
            }
        }
    }

    // ----------------------------------------------------
    // VIEW BOOKING
    // ----------------------------------------------------
    private static void viewBooking() {

        System.out.print("\nEnter Booking ID: ");

        int bookingId;

        try {
            bookingId = Integer.parseInt(scanner.nextLine());
        } catch (NumberFormatException e) {
            System.out.println("Invalid Booking ID.");
            return;
        }

        String sql =
                "SELECT b.booking_id, "
                + "b.passenger_name, "
                + "f.flight_number, "
                + "f.source, "
                + "f.destination, "
                + "f.flight_date, "
                + "b.seats_booked, "
                + "f.price, "
                + "b.booking_date "
                + "FROM bookings b "
                + "JOIN flights f "
                + "ON b.flight_id = f.flight_id "
                + "WHERE b.booking_id = ?";

        try (Connection con =
                     DriverManager.getConnection(
                             URL, USER, PASSWORD);
             PreparedStatement ps =
                     con.prepareStatement(sql)) {

            ps.setInt(1, bookingId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    System.out.println(
                            "Booking not found.");
                    return;
                }

                System.out.println(
                        "\n============== BOOKING DETAILS ==============");

                System.out.println(
                        "Booking ID     : "
                        + rs.getInt("booking_id"));

                System.out.println(
                        "Passenger      : "
                        + rs.getString("passenger_name"));

                System.out.println(
                        "Flight         : "
                        + rs.getString("flight_number"));

                System.out.println(
                        "Route          : "
                        + rs.getString("source")
                        + " -> "
                        + rs.getString("destination"));

                System.out.println(
                        "Flight Date    : "
                        + rs.getDate("flight_date"));

                System.out.println(
                        "Seats Booked   : "
                        + rs.getInt("seats_booked"));

                double price =
                        rs.getDouble("price");

                int seats =
                        rs.getInt("seats_booked");

                System.out.printf(
                        "Total Amount   : %.2f%n",
                        price * seats);

                System.out.println(
                        "Booking Date   : "
                        + rs.getTimestamp("booking_date"));

                System.out.println(
                        "============================================");

            }

        } catch (SQLException e) {

            System.out.println(
                    "Unable to retrieve booking: "
                    + e.getMessage());
        }
    }

    // ----------------------------------------------------
    // CANCEL BOOKING
    // ----------------------------------------------------
    private static void cancelBooking() {

        System.out.print(
                "\nEnter Booking ID to cancel: ");

        int bookingId;

        try {
            bookingId = Integer.parseInt(scanner.nextLine());
        } catch (NumberFormatException e) {
            System.out.println("Invalid Booking ID.");
            return;
        }

        String findSql =
                "SELECT flight_id, seats_booked "
                + "FROM bookings "
                + "WHERE booking_id = ?";

        String deleteSql =
                "DELETE FROM bookings "
                + "WHERE booking_id = ?";

        String restoreSql =
                "UPDATE flights "
                + "SET available_seats = "
                + "available_seats + ? "
                + "WHERE flight_id = ?";

        Connection con = null;

        try {

            con = DriverManager.getConnection(
                    URL, USER, PASSWORD);

            con.setAutoCommit(false);

            int flightId;
            int seatsBooked;

            // Find booking
            try (PreparedStatement ps =
                         con.prepareStatement(findSql)) {

                ps.setInt(1, bookingId);

                try (ResultSet rs =
                             ps.executeQuery()) {

                    if (!rs.next()) {

                        System.out.println(
                                "Booking not found.");

                        con.rollback();
                        return;
                    }

                    flightId =
                            rs.getInt("flight_id");

                    seatsBooked =
                            rs.getInt("seats_booked");
                }
            }

            // Delete booking
            try (PreparedStatement ps =
                         con.prepareStatement(deleteSql)) {

                ps.setInt(1, bookingId);
                ps.executeUpdate();
            }

            // Restore seats
            try (PreparedStatement ps =
                         con.prepareStatement(restoreSql)) {

                ps.setInt(1, seatsBooked);
                ps.setInt(2, flightId);

                ps.executeUpdate();
            }

            con.commit();

            System.out.println(
                    "\nBooking cancelled successfully.");

            System.out.println(
                    seatsBooked
                    + " seat(s) are now available again.");

        } catch (SQLException e) {

            if (con != null) {

                try {
                    con.rollback();
                } catch (SQLException rollbackError) {
                    System.out.println(
                            "Rollback failed: "
                            + rollbackError.getMessage());
                }
            }

            System.out.println(
                    "Cancellation failed: "
                    + e.getMessage());

        } finally {

            if (con != null) {

                try {
                    con.setAutoCommit(true);
                    con.close();
                } catch (SQLException e) {
                    System.out.println(
                            "Connection closing error: "
                            + e.getMessage());
                }
            }
        }
    }
}