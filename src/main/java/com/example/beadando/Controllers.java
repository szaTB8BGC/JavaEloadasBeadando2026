package com.example.beadando;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import soapclient.MNBArfolyamServiceSoap;
import soapclient.MNBArfolyamServiceSoapGetExchangeRatesStringFaultFaultMessage;
import soapclient.MNBArfolyamServiceSoapImpl;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.oanda.v20.Context;
import com.oanda.v20.account.AccountSummary;
import com.oanda.v20.pricing.ClientPrice;
import com.oanda.v20.pricing.PricingGetRequest;
import com.oanda.v20.pricing.PricingGetResponse;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.ui.Model;
import java.util.ArrayList;
import java.util.List;
import com.oanda.v20.instrument.Candlestick;
import com.oanda.v20.instrument.CandlestickGranularity;
import com.oanda.v20.instrument.InstrumentCandlesRequest;
import com.oanda.v20.instrument.InstrumentCandlesResponse;
import com.oanda.v20.primitives.InstrumentName;
import org.springframework.web.bind.annotation.RequestParam;
import com.oanda.v20.order.MarketOrderRequest;
import com.oanda.v20.order.OrderCreateRequest;
import com.oanda.v20.order.OrderCreateResponse;
import com.oanda.v20.order.OrderType;
import com.oanda.v20.order.TimeInForce;
import com.oanda.v20.order.OrderPositionFill;
import com.oanda.v20.trade.Trade;
import com.oanda.v20.trade.TradeListOpenResponse;
import com.oanda.v20.trade.TradeID;
import com.oanda.v20.trade.TradeCloseRequest;
import com.oanda.v20.trade.TradeCloseResponse;
import com.oanda.v20.trade.TradeSpecifier;



@Controller
public class Controllers {

    @GetMapping("/")
    public String Fooldal() {
        return "index";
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

        String xml = service.getExchangeRates(
                messagePrice.getStartDate(),
                messagePrice.getEndDate(),
                messagePrice.getCurrency()
        );

        List<String> dates = new ArrayList<>();
        List<Double> values = new ArrayList<>();
        List<LinkedHashMap<String, String>> rates = new ArrayList<>();

        try {
            Document doc = DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder()
                    .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));

            NodeList dayNodes = doc.getElementsByTagName("Day");
            for (int i = 0; i < dayNodes.getLength(); i++) {
                Element dayEl = (Element) dayNodes.item(i);
                String date = dayEl.getAttribute("date");
                NodeList rateNodes = dayEl.getElementsByTagName("Rate");
                if (rateNodes.getLength() > 0) {
                    Element rateEl = (Element) rateNodes.item(0);
                    String rawValue = rateEl.getTextContent();

                    dates.add(date);
                    values.add(Double.parseDouble(rawValue.replace(",", ".")));

                    LinkedHashMap<String, String> row = new LinkedHashMap<>();
                    row.put("date", date);
                    row.put("unit", rateEl.getAttribute("unit"));
                    row.put("curr", rateEl.getAttribute("curr"));
                    row.put("value", rawValue);
                    rates.add(row);
                }
            }

            Collections.reverse(dates);
            Collections.reverse(values);
            Collections.reverse(rates);
        } catch (Exception e) {
            model.addAttribute("error", "Hiba az XML feldolgozásakor: " + e.getMessage());
        }

        model.addAttribute("currency", messagePrice.getCurrency());
        model.addAttribute("startDate", messagePrice.getStartDate());
        model.addAttribute("endDate", messagePrice.getEndDate());
        model.addAttribute("dates", dates);
        model.addAttribute("values", values);
        model.addAttribute("rates", rates);
        return "result";
    }
    @GetMapping("/forex/account_info")
    public String f1(Model model) {
        Context ctx = new Context(Config.URL,Config.TOKEN);
        try {
            AccountSummary summary = ctx.account.summary(Config.ACCOUNTID).getAccount();
            model.addAttribute("account", summary);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return "account_info";
    }
    @GetMapping("/forex/actual_prices")
    public String actual_prices(Model model) {
        model.addAttribute("par", new MessageActPrice());
        return "form_actual_prices";
    }

    @PostMapping("/forex/actual_prices")
    public String actual_prices2(@ModelAttribute MessageActPrice messageActPrice, Model model) {
        Context ctx = new Context(Config.URL, Config.TOKEN);
        String strOut = "";
        List<String> instruments = new ArrayList<>();
        instruments.add(messageActPrice.getInstrument());
        try {
            PricingGetRequest request = new PricingGetRequest(Config.ACCOUNTID, instruments);
            PricingGetResponse resp = ctx.pricing.get(request);
            for (ClientPrice price : resp.getPrices())
                strOut += price + "\n";
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        model.addAttribute("instr", messageActPrice.getInstrument());
        model.addAttribute("price", strOut);
        return "result_actual_prices";
    }


    @GetMapping("/forex/histar")
    public String historical_prices() {
        return "form_historical_prices";
    }

    @PostMapping("/forex/histar")
    public String historical_prices2(
            @RequestParam("instrument") String instrument,
            @RequestParam("granularity") String granularity,
            Model model) {

        model.addAttribute("instrument", instrument);
        model.addAttribute("granularity", granularity);

        List<Candlestick> candles = new ArrayList<>();

        try {
            Context ctx = new Context(Config.URL, Config.TOKEN);

            InstrumentCandlesRequest request =
                    new InstrumentCandlesRequest(
                            new InstrumentName(instrument));

            request.setGranularity(
                    CandlestickGranularity.valueOf(granularity));

            request.setCount(10L);
            request.setPrice("M");

            InstrumentCandlesResponse response =
                    ctx.instrument.candles(request);

            candles = response.getCandles();

        } catch (Exception e) {
            model.addAttribute("error",
                    "Hiba történt az árfolyamok lekérdezésekor.");
        }

        model.addAttribute("candles", candles);

        return "result_historical_prices";
    }


    @GetMapping("/forex/nyit")
    public String open_position() {
        return "form_open_position";
    }

    @PostMapping("/forex/nyit")
    public String open_position2(
            @RequestParam("instrument") String instrument,
            @RequestParam("direction") String direction,
            @RequestParam("units") long units,
            Model model) {

        model.addAttribute("instrument", instrument);
        model.addAttribute("direction", direction);
        model.addAttribute("units", units);

        // Kizárólag demószámla használata
        if (!"https://api-fxpractice.oanda.com".equals(Config.URL)) {
            model.addAttribute("error",
                    "Csak Oanda demószámla használható!");
            return "result_open_position";
        }

        // Bemeneti adatok ellenőrzése
        if (units <= 0 ||
                !List.of("LONG", "SHORT").contains(direction) ||
                !List.of("EUR_USD", "USD_CHF",
                        "GBP_USD", "USD_JPY").contains(instrument)) {

            model.addAttribute("error",
                    "Érvénytelen pozíciónyitási adatok!");

            return "result_open_position";
        }

        try {
            Context ctx = new Context(Config.URL, Config.TOKEN);

            long signedUnits = direction.equals("SHORT")
                    ? -units : units;

            MarketOrderRequest marketOrder =
                    new MarketOrderRequest();

            marketOrder.setType(OrderType.MARKET);
            marketOrder.setInstrument(instrument);
            marketOrder.setUnits(String.valueOf(signedUnits));
            marketOrder.setTimeInForce(TimeInForce.FOK);
            marketOrder.setPositionFill(
                    OrderPositionFill.OPEN_ONLY);

            OrderCreateRequest request =
                    new OrderCreateRequest(Config.ACCOUNTID);

            request.setOrder(marketOrder);

            OrderCreateResponse response =
                    ctx.order.create(request);

            if (response.getOrderFillTransaction() != null
                    && response.getOrderFillTransaction().getId() != null
                    && response.getOrderFillTransaction().getTradeOpened() != null) {

                model.addAttribute("success",
                        "Sikeres pozíciónyitás!");

                model.addAttribute("result",
                        response.getOrderFillTransaction()
                                .toString());

            } else if (response.getOrderCancelTransaction() != null
                    && response.getOrderCancelTransaction().getReason() != null) {

                model.addAttribute("error",
                        "A megbízás törlésének oka: "
                                + response.getOrderCancelTransaction().getReason());

            } else {

                model.addAttribute("error",
                        "A megbízás nem teljesült. Ismeretlen ok.");

            }

        } catch (Exception e) {

            model.addAttribute("error",
                    "Hiba történt a pozíciónyitás során.");

        }

        return "result_open_position";
    }


    @GetMapping("/forex/poz")
    public String open_positions(Model model) {

        List<Trade> trades = new ArrayList<>();

        try {
            Context ctx = new Context(Config.URL, Config.TOKEN);

            TradeListOpenResponse response =
                    ctx.trade.listOpen(Config.ACCOUNTID);

            if (response.getTrades() != null) {
                trades = response.getTrades();
            }

        } catch (Exception e) {

            model.addAttribute("error",
                    "Hiba történt a nyitott ügyletek lekérdezésekor.");

            e.printStackTrace();
        }

        model.addAttribute("trades", trades);
        model.addAttribute("tradeCount", trades.size());

        return "open_positions";
    }


    @GetMapping("/forex/zar")
    public String close_position() {
        return "form_close_position";
    }

    @PostMapping("/forex/zar")
    public String close_position2(
            @RequestParam("tradeId") String tradeId,
            Model model) {

        model.addAttribute("tradeId", tradeId);

        // Kizárólag demószámla használata
        if (!"https://api-fxpractice.oanda.com".equals(Config.URL)) {

            model.addAttribute("error",
                    "Csak Oanda demószámla használható!");

            return "result_close_position";
        }

        // Trade ID ellenőrzése
        if (!tradeId.matches("[1-9][0-9]*")) {

            model.addAttribute("error",
                    "Érvénytelen Trade ID!");

            return "result_close_position";
        }

        try {

            Context ctx = new Context(Config.URL, Config.TOKEN);

            TradeCloseRequest request =
                    new TradeCloseRequest(
                            Config.ACCOUNTID,
                            new TradeSpecifier(tradeId));

            // A teljes ügylet lezárása
            request.setUnits("ALL");

            TradeCloseResponse response =
                    ctx.trade.close(request);

            if (response.getOrderFillTransaction() != null
                    && response.getOrderFillTransaction().getId() != null) {

                model.addAttribute("success",
                        "Sikeres pozíciólezárás!");

                model.addAttribute("result",
                        response.getOrderFillTransaction()
                                .toString());

            } else if (response.getOrderCancelTransaction() != null
                    && response.getOrderCancelTransaction().getReason() != null) {

                model.addAttribute("error",
                        "A megbízás törlésének oka: "
                                + response.getOrderCancelTransaction()
                                .getReason());

            } else {

                model.addAttribute("error",
                        "A lezárás nem igazolható. "
                                + "Ellenőrizze a nyitott ügyleteket!");

            }

        } catch (Exception e) {

            model.addAttribute("error",
                    "Hiba történt a pozíció lezárása során. "
                            + "Ellenőrizze a nyitott ügyleteket!");

        }

        return "result_close_position";
    }

}