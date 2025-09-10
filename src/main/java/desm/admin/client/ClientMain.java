package desm.admin.client;

import com.google.gson.Gson;
import desm.common.ActivePlants;
import desm.common.AvgResponse;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.Scanner;

// Client code that interacts with the admin server, terminal application
public class ClientMain {
    public static void main(String[] args) throws Exception {
        // Get the base URL from the arguments, default to localhost:8080
        // Create a new HTTP client, Gson for JSON serialization
        String base = args.length > 0 ? args[0] : "http://localhost:8080";
        HttpClient http = HttpClient.newHttpClient();
        Gson gson = new Gson();

        // Create a new scanner for user input, wrapped in a try-with-resources to
        // ensure it's closed
        try (Scanner sc = new Scanner(System.in)) {
            System.out.println("Admin Client started (server=" + base + ")");
            while (true) {
                System.out.println("1) List plants\n2) Avg CO2 [from,to]\n0) Exit");
                if (!sc.hasNextLine()) { System.out.println("No input detected. Exiting."); return; }
                String choice = sc.nextLine().trim();
                // If the user chooses to exit, exit the program
                if ("0".equals(choice))
                    return;
                // If the user chooses to list plants, send a request to the admin server and print the response
                if ("1".equals(choice)) {
                    HttpRequest req = HttpRequest.newBuilder().uri(URI.create(base + "/plants")).build();
                    HttpResponse<String> res = http.send(req,
                            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

                    if (res.statusCode() == 200) {
                        // Parse the response body as an ActivePlants object
                        ActivePlants plants = gson.fromJson(res.body(), ActivePlants.class);
                        System.out.println("Active plants: " + plants.getActive().size());
                        // Print the active plants
                        plants.getActive()
                                .forEach(p -> System.out.println(p.getId() + " @ " + p.getHost() + ":" + p.getPort()));
                    } else {
                        System.out.println("Error: " + res.statusCode());
                    }
                    // If the user chooses to average CO2, send a request to the admin server and print the response
                } else if ("2".equals(choice)) {
                    try {
                        // Suggest defaults: last 5 minutes in seconds-of-day
                        int now = LocalTime.now().toSecondOfDay();
                        long defFrom = Math.max(0, now - 300);
                        long defTo = now;

                        System.out.print("from (sec, default=" + defFrom + "): ");
                        if (!sc.hasNextLine()) { System.out.println("No input. Exiting."); return; }
                        String sFrom = sc.nextLine().trim();
                        long from = sFrom.isEmpty() ? defFrom : Long.parseLong(sFrom);

                        System.out.print("to (sec, default=" + defTo + "): ");
                        if (!sc.hasNextLine()) { System.out.println("No input. Exiting."); return; }
                        String sTo = sc.nextLine().trim();
                        long to = sTo.isEmpty() ? defTo : Long.parseLong(sTo);
                        // Get the plantId from the user, if provided
                        System.out.print("plantId (optional): ");
                        if (!sc.hasNextLine()) { System.out.println("No input. Exiting."); return; }
                        String pid = sc.nextLine().trim();

                        // Create the URL for the request using the from, to, and plantId
                        String url = base + "/pollution/avg?from=" + from + "&to=" + to
                                + (pid.isEmpty() ? "" : ("&plantId=" + pid));
                        HttpRequest req = HttpRequest.newBuilder().uri(URI.create(url)).build();
                        HttpResponse<String> res = http.send(req,
                                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                        if (res.statusCode() == 200) {
                            // Parse the response body as an AvgResponse object
                            AvgResponse a = gson.fromJson(res.body(), AvgResponse.class);
                            System.out.println("Average: " + a.getAvg());
                        } else {
                            System.out.println("Error: " + res.statusCode());
                        }
                    } catch (Exception e) {
                        System.out.println("Invalid input");
                    }
                }
            }
        }
    }
}
