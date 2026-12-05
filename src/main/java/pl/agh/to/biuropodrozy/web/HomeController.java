package pl.agh.to.biuropodrozy.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Strona startowa prowadzi do zestawienia umów. */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "redirect:/contracts";
    }
}
