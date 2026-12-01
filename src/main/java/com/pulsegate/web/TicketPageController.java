package com.pulsegate.web;

import com.pulsegate.ticket.TatkalBookingService;
import com.pulsegate.ticket.TatkalException;
import java.security.Principal;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class TicketPageController {

    private final TatkalBookingService booking;

    public TicketPageController(TatkalBookingService booking) {
        this.booking = booking;
    }

    @GetMapping("/bookings")
    public String myBookings(Principal user, Model model) {
        model.addAttribute("tickets", booking.ticketsOf(user.getName()));
        return "bookings";
    }

    @GetMapping("/tickets/{pnr}")
    public String ticket(@PathVariable String pnr, Authentication auth, Model model) {
        model.addAttribute("t", booking.ticket(pnr, auth.getName(), isAdmin(auth)));
        return "ticket";
    }

    @PostMapping("/tickets/{pnr}/cancel")
    public String cancel(@PathVariable String pnr, Authentication auth, RedirectAttributes redirect) {
        try {
            booking.cancel(pnr, auth.getName(), isAdmin(auth));
            redirect.addFlashAttribute("notice", "Ticket cancelled. The berths have been released for other passengers.");
        } catch (TatkalException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/tickets/" + pnr;
    }

    private static boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }
}
