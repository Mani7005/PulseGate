package com.pulsegate.web;

import com.pulsegate.rail.RailClock;
import com.pulsegate.rail.RailService;
import com.pulsegate.rail.view.DateOption;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class HomeController {

    private final RailService rail;

    public HomeController(RailService rail) {
        this.rail = rail;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("stations", rail.stations());
        model.addAttribute("dates", rail.journeyDates());
        return "home";
    }

    @GetMapping("/trains")
    public String trains(@RequestParam(required = false) String from,
                         @RequestParam(required = false) String to,
                         @RequestParam(required = false) String date,
                         Model model) {
        List<DateOption> dates = rail.journeyDates();
        LocalDate day = parseDate(date, dates);
        boolean sameStation = from != null && !from.isBlank() && from.equals(to);

        model.addAttribute("stations", rail.stations());
        model.addAttribute("dates", dates);
        model.addAttribute("from", from == null ? "" : from);
        model.addAttribute("to", to == null ? "" : to);
        model.addAttribute("date", day.toString());
        model.addAttribute("dayText", RailClock.day(day));
        model.addAttribute("sameStation", sameStation);
        model.addAttribute("results", sameStation ? List.of() : rail.search(from, to, day));
        return "trains";
    }

    private static LocalDate parseDate(String date, List<DateOption> dates) {
        try {
            if (date != null && !date.isBlank()) {
                return LocalDate.parse(date);
            }
        } catch (Exception ignored) {
            // fall through to the default
        }
        return dates.isEmpty() ? RailClock.today().plusDays(1) : LocalDate.parse(dates.get(0).value());
    }
}
