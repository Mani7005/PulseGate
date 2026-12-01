package com.pulsegate.web;

import com.pulsegate.rail.BerthPreference;
import com.pulsegate.rail.RailService;
import com.pulsegate.ticket.Gender;
import com.pulsegate.ticket.TatkalBookingService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class BookingPageController {

    private final RailService rail;

    public BookingPageController(RailService rail) {
        this.rail = rail;
    }

    @GetMapping("/book/{quotaId}")
    public String book(@PathVariable Long quotaId, Model model) {
        model.addAttribute("q", rail.quota(quotaId));
        model.addAttribute("genders", Gender.values());
        model.addAttribute("preferences", BerthPreference.values());
        model.addAttribute("maxPassengers", TatkalBookingService.MAX_PASSENGERS);
        return "book";
    }
}
