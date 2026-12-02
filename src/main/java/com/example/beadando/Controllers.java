package com.example.beadando;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import soapclient.MNBArfolyamServiceSoap;
import soapclient.MNBArfolyamServiceSoapGetExchangeRatesStringFaultFaultMessage;
import soapclient.MNBArfolyamServiceSoapImpl;

@Controller
public class Controllers {

    @GetMapping("/")
    public String Fooldal() {
        return "mainpage";
    }

    @GetMapping("/soap")
    public String soap1(Model model) {
        model.addAttribute("messagePrice", new MessagePrice());
        return "form";
    }

    @PostMapping("/soap")
    public String soap2(@ModelAttribute MessagePrice messagePrice, Model model)
            throws MNBArfolyamServiceSoapGetExchangeRatesStringFaultFaultMessage {
        MNBArfolyamServiceSoapImpl impl = new MNBArfolyamServiceSoapImpl();
        MNBArfolyamServiceSoap service = impl.getCustomBindingMNBArfolyamServiceSoap();

        String strOut = "Currency: " + messagePrice.getCurrency()
                + "; Start date: " + messagePrice.getStartDate()
                + "; End date: " + messagePrice.getEndDate() + "; ";
        strOut += service.getExchangeRates(
                messagePrice.getStartDate(),
                messagePrice.getEndDate(),
                messagePrice.getCurrency()
        );

        model.addAttribute("sendOut", strOut);
        return "result";
    }
}