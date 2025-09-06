package com.example.restaurant;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Optional;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;

public class HomeController {

    private static final int MIN_PARTY_SIZE = 1;
    private static final int MAX_PARTY_SIZE = 10;
    private static final int MIN_TABLE_ID = 1;
    private static final int MAX_TABLE_ID = 30;

    private static ArrayList<Reservation> reservationList = new ArrayList<>();
    private static ArrayList<Table> tablesList = new ArrayList<>();
    private static WaitingList waitingList = Reservation.getWaitingList();
    private NotificationSystem notifications = new NotificationSystem();
    private static ReservationBST rTree = new ReservationBST();


    // Helper class for dialog data
    private static class ReservationData {
        String name;
        String contact;
        LocalDate date;
        String time;
        int partySize;
        int tableID;
        boolean vip;

        ReservationData(String name, String contact, LocalDate date, String time, int partySize, int tableID, boolean vip) {
            this.name = name;
            this.contact = contact;
            this.date = date;
            this.time = time;
            this.partySize = partySize;
            this.tableID = tableID;
            this.vip = vip;
        }
    }

    public void makeReservation() {
        // Step 1: Collect main reservation details (excluding Table ID)
        javafx.scene.control.Dialog<ReservationData> dialog = new javafx.scene.control.Dialog<>();
        dialog.setTitle("New Reservation");
        dialog.setHeaderText("Enter reservation details:");

        javafx.scene.control.ButtonType nextButtonType = new javafx.scene.control.ButtonType("Next", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(nextButtonType, javafx.scene.control.ButtonType.CANCEL);

        javafx.scene.control.TextField nameField = new javafx.scene.control.TextField();
        nameField.setPromptText("Customer Name");

        javafx.scene.control.TextField contactField = new javafx.scene.control.TextField();
        contactField.setPromptText("Phone or Email");

        javafx.scene.control.DatePicker datePicker = new javafx.scene.control.DatePicker();
        datePicker.setPromptText("Reservation Date");

        javafx.scene.control.ComboBox<String> timeBox = new javafx.scene.control.ComboBox<>();
        timeBox.setEditable(false);
        for (int hour = 11; hour <= 22; hour++) {
            timeBox.getItems().add(String.format("%02d:00", hour));
            timeBox.getItems().add(String.format("%02d:30", hour));
        }

        javafx.scene.control.Spinner<Integer> partySpinner = new javafx.scene.control.Spinner<>(MIN_PARTY_SIZE, MAX_PARTY_SIZE, MIN_PARTY_SIZE);
        partySpinner.setEditable(true);

        javafx.scene.control.CheckBox vipBox = new javafx.scene.control.CheckBox("VIP Reservation");

        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.add(new javafx.scene.control.Label("Name:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new javafx.scene.control.Label("Contact:"), 0, 1);
        grid.add(contactField, 1, 1);
        grid.add(new javafx.scene.control.Label("Date:"), 0, 2);
        grid.add(datePicker, 1, 2);
        grid.add(new javafx.scene.control.Label("Time:"), 0, 3);
        grid.add(timeBox, 1, 3);
        grid.add(new javafx.scene.control.Label("Party Size:"), 0, 4);
        grid.add(partySpinner, 1, 4);
        grid.add(vipBox, 1, 5);

        dialog.getDialogPane().setContent(grid);

        dialog.setResultConverter(dialogButton -> {
            if (dialogButton == nextButtonType) {
                return new ReservationData(
                        nameField.getText(),
                        contactField.getText(),
                        datePicker.getValue(),
                        timeBox.getValue(),
                        partySpinner.getValue(),
                        -1, // Table ID will be set later
                        vipBox.isSelected()
                );
            }
            return null;
        });

        Optional<ReservationData> result = dialog.showAndWait();

        if (result.isPresent()) {
            ReservationData data = result.get();

            // Step 2: Validate input
            StringBuilder errors = new StringBuilder();
            if (data.name == null || data.name.trim().isEmpty()) errors.append("Name is required.\n");
            if (data.contact == null || data.contact.trim().isEmpty()) errors.append("Contact is required.\n");
            if (data.date == null) errors.append("Date is required.\n");
            else if (data.date.isBefore(LocalDate.now())) errors.append("Date must be today or in the future.\n");
            if (data.time == null || data.time.isEmpty()) errors.append("Time is required.\n");

            if (errors.length() > 0) {
                showAlert("Input Error", errors.toString(), AlertType.ERROR);
                return;
            }

            // Step 3: Show table info and Table ID selection dialog
            String tableInfo =
                    "\nTables are grouped as follows:\n" +
                            "+----------------+-------+\n" +
                            "|    Table ID    | Range |\n" +
                            "+----------------+-------+\n" +
                            "|     1 - 3      |   1   |\n" +
                            "|     4 - 6      |   2   |\n" +
                            "|     7 - 9      |   3   |\n" +
                            "|    10 - 12     |   4   |\n" +
                            "|    13 - 15     |   5   |\n" +
                            "|    16 - 18     |   6   |\n" +
                            "|    19 - 21     |   7   |\n" +
                            "|    22 - 24     |   8   |\n" +
                            "|    25 - 27     |   9   |\n" +
                            "|    28 - 30     |   10  |\n" +
                            "+----------------+-------+\n\n" +
                            "Enter Table ID for the reservation (1-30):";

            javafx.scene.control.TextInputDialog tableDialog = new javafx.scene.control.TextInputDialog(String.valueOf(MIN_TABLE_ID));
            tableDialog.setTitle("Select Table");
            tableDialog.setHeaderText(tableInfo);
            tableDialog.setContentText("Table ID:");

            Optional<String> tableResult = tableDialog.showAndWait();
            if (tableResult.isEmpty()) return;
            int tableID;
            try {
                tableID = Integer.parseInt(tableResult.get().trim());
                if (tableID < MIN_TABLE_ID || tableID > MAX_TABLE_ID) {
                    showAlert("Input Error", "Table ID must be between 1 and 30.", AlertType.ERROR);
                    return;
                }
            } catch (Exception e) {
                showAlert("Input Error", "Invalid Table ID. Please try again.", AlertType.ERROR);
                return;
            }

            // Step 4: Show summary and confirm
            String summary = String.format(
                    "Name: %s\nContact: %s\nDate: %s\nTime: %s\nParty Size: %d\nTable ID: %d\nVIP: %s",
                    data.name, data.contact, data.date, data.time, data.partySize, tableID, data.vip ? "Yes" : "No"
            );
            Alert confirmAlert = new Alert(AlertType.CONFIRMATION, summary, javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
            confirmAlert.setTitle("Confirm Reservation");
            confirmAlert.setHeaderText("Please confirm the reservation details:");
            Optional<javafx.scene.control.ButtonType> confirmation = confirmAlert.showAndWait();
            if (confirmation.isEmpty() || confirmation.get() != javafx.scene.control.ButtonType.OK) return;

            // Step 5: Create reservation and update system
            Reservation newReservation = new Reservation();
            newReservation.createReservation(
                    data.name, data.contact, data.date.toString(), data.time, data.partySize, tableID, data.vip
            );
           // Reservation newReservation = new Reservation();
          //  newReservation.createReservation(customerName, contactInfo, dateInput, timeInput, partySize, tableID, isVip);

            if ("Confirmed".equalsIgnoreCase(newReservation.getStatus())) {
                reservationList.add(newReservation);
                showAlert("Reservation Confirmed", newReservation.toString(), AlertType.INFORMATION);
                notifications.sendConfirmation(newReservation.getCustomerName(), newReservation.getReservationID());
                rTree.insert(newReservation);
            } else {
                showAlert("Reservation Failed", "Could not confirm reservation.", AlertType.ERROR);
            }
        }
    }


    public void UpdateR() {
        // Prompt for Reservation ID
        javafx.scene.control.TextInputDialog idDialog = new javafx.scene.control.TextInputDialog();
        idDialog.setTitle("Update Reservation");
        idDialog.setHeaderText("Enter Reservation ID to update:");
        Optional<String> idResult = idDialog.showAndWait();
        if (idResult.isEmpty()) return;

        int IDofTheR;
        try {
            IDofTheR = Integer.parseInt(idResult.get().trim());
        } catch (NumberFormatException e) {
            showAlert("Input Error", "Invalid Reservation ID.", AlertType.ERROR);
            return;
        }

        Reservation reservationUpdated = rTree.search(IDofTheR);
        if (reservationUpdated == null) {
            showAlert("Not Found", "Reservation not found.", AlertType.ERROR);
            return;
        }

        // Show current reservation info
        showAlert("Current Reservation", reservationUpdated.toString(), AlertType.INFORMATION);

        // Contact info
        javafx.scene.control.TextInputDialog contactDialog = new javafx.scene.control.TextInputDialog(reservationUpdated.toString());
        contactDialog.setTitle("Update Reservation");
        contactDialog.setHeaderText("Enter new contact information (phone/email):");
        Optional<String> contactResult = contactDialog.showAndWait();
        if (contactResult.isEmpty()) return;
        String contactInfo = contactResult.get().trim();

        // Date
        LocalDate newDate = null;
        while (newDate == null) {
            javafx.scene.control.TextInputDialog dateDialog = new javafx.scene.control.TextInputDialog(reservationUpdated.getDate().toString());
            dateDialog.setTitle("Update Reservation");
            dateDialog.setHeaderText("Enter new reservation date (YYYY-MM-DD):");
            Optional<String> dateResult = dateDialog.showAndWait();
            if (dateResult.isEmpty()) return;
            try {
                newDate = LocalDate.parse(dateResult.get().trim());
            } catch (Exception e) {
                showAlert("Input Error", "Invalid date format. Please try again.", AlertType.ERROR);
            }
        }

        // Time
        String newTime = null;
        while (newTime == null) {
            javafx.scene.control.TextInputDialog timeDialog = new javafx.scene.control.TextInputDialog(""+reservationUpdated.getTime());
            timeDialog.setTitle("Update Reservation");
            timeDialog.setHeaderText("Enter new reservation time (HH:mm):");
            Optional<String> timeResult = timeDialog.showAndWait();
            if (timeResult.isEmpty()) return;
            try {
                java.time.LocalTime.parse(timeResult.get().trim());
                newTime = timeResult.get().trim();
            } catch (Exception e) {
                showAlert("Input Error", "Invalid time format. Please try again.", AlertType.ERROR);
            }
        }

        // Party size
        int partySize = reservationUpdated.getPartySize();
        while (true) {
            javafx.scene.control.TextInputDialog partyDialog = new javafx.scene.control.TextInputDialog(String.valueOf(partySize));
            partyDialog.setTitle("Update Reservation");
            partyDialog.setHeaderText("Enter party size between 1-10:");
            Optional<String> partyResult = partyDialog.showAndWait();
            if (partyResult.isEmpty()) return;
            try {
                int input = Integer.parseInt(partyResult.get().trim());
                if (input >= MIN_PARTY_SIZE && input <= MAX_PARTY_SIZE) {
                    partySize = input;
                    break;
                } else {
                    showAlert("Input Error", "Party size must be between 1 and 10.", AlertType.ERROR);
                }
            } catch (Exception e) {
                showAlert("Input Error", "Invalid number. Please try again.", AlertType.ERROR);
            }
        }

        // Show table info and get Table ID
        String tableInfo =
                "\nTables are grouped as follows:\n" +
                        "+----------------+-----+\n" +
                        "|  Table Range   | ID  |\n" +
                        "+----------------+-----+\n" +
                        "|    1 - 3       |  1  |\n" +
                        "|    4 - 6       |  2  |\n" +
                        "|    7 - 9       |  3  |\n" +
                        "|   10 - 12      |  4  |\n" +
                        "|   13 - 15      |  5  |\n" +
                        "|   16 - 18      |  6  |\n" +
                        "|   19 - 21      |  7  |\n" +
                        "|   22 - 24      |  8  |\n" +
                        "|   25 - 27      |  9  |\n" +
                        "|   28 - 30      | 10  |\n" +
                        "+----------------+-----+\n";
        showAlert("Table Info", tableInfo, AlertType.INFORMATION);

        int tableID = reservationUpdated.getTable().getTableID();
        while (true) {
            javafx.scene.control.TextInputDialog tableDialog = new javafx.scene.control.TextInputDialog(String.valueOf(tableID));
            tableDialog.setTitle("Update Reservation");
            tableDialog.setHeaderText("Enter the new Table ID (1-30):");
            Optional<String> tableResult = tableDialog.showAndWait();
            if (tableResult.isEmpty()) return;
            try {
                int input = Integer.parseInt(tableResult.get().trim());
                if (input >= MIN_TABLE_ID && input <= MAX_TABLE_ID) {
                    tableID = input;
                    break;
                } else {
                    showAlert("Input Error", "Table ID must be between 1 and 30.", AlertType.ERROR);
                }
            } catch (Exception e) {
                showAlert("Input Error", "Invalid Table ID. Please try again.", AlertType.ERROR);
            }
        }

        // Update the reservation
        reservationUpdated.updateReservation(IDofTheR, contactInfo, newDate.toString(), newTime, partySize, tableID);
        showAlert("Success", "Reservation updated successfully.", AlertType.INFORMATION);
    }

    public void cancelReservation() {
        // Prompt for reservation ID
        javafx.scene.control.TextInputDialog idDialog = new javafx.scene.control.TextInputDialog();
        idDialog.setTitle("Cancel Reservation");
        idDialog.setHeaderText("Enter Reservation ID to cancel:");
        Optional<String> idResult = idDialog.showAndWait();
        if (idResult.isEmpty()) return;

        int reservationID;
        try {
            reservationID = Integer.parseInt(idResult.get().trim());
        } catch (NumberFormatException e) {
            showAlert("Input Error", "Invalid Reservation ID.", AlertType.ERROR);
            return;
        }

        Reservation canceledR = rTree.search(reservationID);

        if (canceledR != null) {
            Reservation next = waitingList.removeFromWaitingList(canceledR.getTable().getCapacity());
            if (next != null) {
                next.setTable(canceledR.getTable());
            }
            canceledR.cancelReservation();
            rTree.delete(canceledR.getReservationID());
            showAlert("Success", "Reservation canceled successfully.", AlertType.INFORMATION);

            if (next != null) {
                showAlert("Waiting List", "Moving a reservation from the waiting list...", AlertType.INFORMATION);
                notifications.notifyAvailability(next.getCustomerName(), next.getTable().getCapacity());

                // Prompt for new date
                LocalDate newDate = null;
                while (newDate == null) {
                    javafx.scene.control.TextInputDialog dateDialog = new javafx.scene.control.TextInputDialog();
                    dateDialog.setTitle("New Date");
                    dateDialog.setHeaderText("Enter the new date (YYYY-MM-DD):");
                    Optional<String> dateResult = dateDialog.showAndWait();
                    if (dateResult.isEmpty()) return;
                    try {
                        newDate = LocalDate.parse(dateResult.get().trim());
                    } catch (Exception e) {
                        showAlert("Input Error", "Invalid date format. Please try again.", AlertType.ERROR);
                    }
                }
                next.setDate(newDate);

                // Prompt for new time
                String newTime = null;
                while (newTime == null) {
                    javafx.scene.control.TextInputDialog timeDialog = new javafx.scene.control.TextInputDialog();
                    timeDialog.setTitle("New Time");
                    timeDialog.setHeaderText("Enter the new time (HH:mm):");
                    Optional<String> timeResult = timeDialog.showAndWait();
                    if (timeResult.isEmpty()) return;
                    try {
                        next.setTime(java.time.LocalTime.parse(timeResult.get().trim()));
                        newTime = timeResult.get().trim();
                    } catch (Exception e) {
                        showAlert("Input Error", "Invalid time format. Please try again.", AlertType.ERROR);
                    }
                }

                next.setStatus("Confirmed");
                next.getTable().setTableID(canceledR.getTable().getTableID());

                try {
                    rTree.insert(next);
                    showAlert("Success", "Reservation successfully moved from waiting list and confirmed.", AlertType.INFORMATION);
                } catch (Exception e) {
                    showAlert("Error", "Error inserting reservation into rTree. Reservation not confirmed.", AlertType.ERROR);
                }
            }
        } else {
            showAlert("Not Found", "Reservation not found.", AlertType.ERROR);
        }
    }

    public void checkout() {
        // Prompt for Table ID
        javafx.scene.control.TextInputDialog tableIdDialog = new javafx.scene.control.TextInputDialog();
        tableIdDialog.setTitle("Checkout Table");
        tableIdDialog.setHeaderText("Enter Table ID to checkout:");
        Optional<String> tableIdResult = tableIdDialog.showAndWait();
        if (tableIdResult.isEmpty()) return;

        int tableID;
        try {
            tableID = Integer.parseInt(tableIdResult.get().trim());
        } catch (NumberFormatException e) {
            showAlert("Input Error", "Invalid Table ID.", AlertType.ERROR);
            return;
        }

        Table checkedout = Table.getTable(tableID);
        if (checkedout == null) {
            showAlert("Not Found", "Table not found.", AlertType.ERROR);
            return;
        }

        for (Table table : tablesList) {
            if (table.getTableID() == checkedout.getTableID() && !checkedout.isAvailable()) {
                Reservation currentReservation = checkedout.getCurrentReservation();
                showAlert("Checkout", "Checking out Table " + tableID + " for Reservation: " + currentReservation.getCustomerName(), AlertType.INFORMATION);

                Reservation nextReservation = waitingList.removeFromWaitingList(checkedout.getCapacity());
                checkedout.setAvailable(true);
                currentReservation.setStatus("CheckedOut");

                if (nextReservation != null) {
                    nextReservation.setTable(checkedout);
                    notifications.notifyAvailability(nextReservation.getCustomerName(), nextReservation.getTable().getCapacity());
                    showAlert("Waiting List", "Moving the reservation from the waiting list...", AlertType.INFORMATION);

                    // Prompt for new date
                    LocalDate newDate = null;
                    while (newDate == null) {
                        javafx.scene.control.TextInputDialog dateDialog = new javafx.scene.control.TextInputDialog();
                        dateDialog.setTitle("New Date");
                        dateDialog.setHeaderText("Enter the new date (YYYY-MM-DD):");
                        Optional<String> dateResult = dateDialog.showAndWait();
                        if (dateResult.isEmpty()) return;
                        try {
                            newDate = LocalDate.parse(dateResult.get().trim());
                        } catch (Exception e) {
                            showAlert("Input Error", "Invalid date format. Please try again.", AlertType.ERROR);
                        }
                    }
                    nextReservation.setDate(newDate);

                    // Prompt for new time
                    String newTime = null;
                    while (newTime == null) {
                        javafx.scene.control.TextInputDialog timeDialog = new javafx.scene.control.TextInputDialog();
                        timeDialog.setTitle("New Time");
                        timeDialog.setHeaderText("Enter the new time (HH:mm):");
                        Optional<String> timeResult = timeDialog.showAndWait();
                        if (timeResult.isEmpty()) return;
                        try {
                            nextReservation.setTime(java.time.LocalTime.parse(timeResult.get().trim()));
                            newTime = timeResult.get().trim();
                        } catch (Exception e) {
                            showAlert("Input Error", "Invalid time format. Please try again.", AlertType.ERROR);
                        }
                    }

                    nextReservation.setStatus("Confirmed");

                    try {
                        rTree.insert(nextReservation);
                        showAlert("Success", "Reservation successfully moved from waiting list and confirmed.", AlertType.INFORMATION);
                    } catch (Exception e) {
                        showAlert("Error", "Error inserting reservation into rTree. Reservation not confirmed.", AlertType.ERROR);
                    }
                } else {
                    showAlert("Waiting List", "No reservation available in the waiting list for this table.", AlertType.INFORMATION);
                }
                return;
            }
        }
        showAlert("Checkout", "Table " + tableID + " is either not found or already available.", AlertType.INFORMATION);
    }

    public void showReservationsPreOrder() {
        String preOrder = rTree.getPreOrderString();
        showAlert("Reservations (Pre-Order)", preOrder, AlertType.INFORMATION);
    }

    public void showWaitingList() {
        StringBuilder sb = new StringBuilder();
        sb.append("Current Waiting List:\n\n");
        if (waitingList == null || waitingList.isEmpty()) {
            sb.append("No reservations in the waiting list.");
        } else {
            int i = 1;
            for (Reservation r : waitingList.getAll()) {
                sb.append(i++)
                        .append(". ")
                        .append(r.toString())
                        .append("\n");
            }
        }
        showAlert("Waiting List", sb.toString(), AlertType.INFORMATION);
    }

    public void showNotifications() {
        String notificationsText = notifications.notificationsQueue.getAllNotifications();
        showAlert("Notifications", notificationsText, AlertType.INFORMATION);
    }

    public void showAllReports() {
        StringBuilder report = new StringBuilder();
        report.append(ReportGenerator.getReservationReport());
        report.append(ReportGenerator.getPeakTimeReport());
        report.append(ReportGenerator.getCustomerAnalytics());
        showAlert("All Reports", report.toString(), AlertType.INFORMATION);
    }

    private void showAlert(String title, String message, AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}