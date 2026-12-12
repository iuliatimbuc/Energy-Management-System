package ro.ds.chat.service;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Optional;

@Component
public class RuleEngine {

    private record Rule(List<String> en, List<String> ro, String answerEn, String answerRo) {}

    private final List<Rule> rules = List.of(
            new Rule(List.of("hello", "hi ", "hey", "good morning"),
                    List.of("buna", "salut", "neata", "servus"),
                    "Hello! I'm the EMS assistant. Ask me about your devices, consumption, alerts or your account.",
                    "Bună! Sunt asistentul EMS. Mă poți întreba despre dispozitive, consum, alerte sau contul tău."),
            new Rule(List.of("add device", "new device", "add a device", "register device"),
                    List.of("adaug", "dispozitiv nou", "adauga"),
                    "Devices are added by an administrator. Switch to the 'Admin' tab and ask them to add and assign it to your account.",
                    "Dispozitivele sunt adăugate de administrator. Treci pe tab-ul 'Admin' și cere-i să îl adauge și să ți-l asigneze."),
            new Rule(List.of("my devices", "see devices", "no devices", "device missing"),
                    List.of("dispozitivele mele", "nu vad dispozitiv", "unde sunt dispozitivele", "lipseste"),
                    "Your devices are listed under 'My devices' on your dashboard. If one is missing, it is not assigned to your account yet - ask an administrator.",
                    "Dispozitivele tale apar la 'My devices' pe pagina principală. Dacă lipsește unul, nu ți-a fost încă asignat - întreabă administratorul."),
            new Rule(List.of("max consumption", "maximum consumption", "limit", "threshold"),
                    List.of("consum maxim", "limita", "prag"),
                    "Each device has a maximum hourly consumption (kWh), set by the administrator. If a device goes over it in one hour, you get a notification.",
                    "Fiecare dispozitiv are un consum maxim pe oră (kWh), setat de administrator. Dacă îl depășește într-o oră, primești o notificare."),
            new Rule(List.of("notification", "alert", "warning"),
                    List.of("notificar", "alert", "avertizar"),
                    "Overconsumption alerts appear in real time at the top right of your dashboard. Only the owner of the device receives them.",
                    "Alertele de supraconsum apar în timp real în dreapta sus. Le primește doar proprietarul dispozitivului."),
            new Rule(List.of("chart", "graph", "history", "yesterday", "consumption for"),
                    List.of("grafic", "istoric", "ieri", "consumul pe"),
                    "Use the 'Energy consumption per hour' chart: pick a day from the calendar and a device (or all devices) to see the hourly kWh.",
                    "Folosește graficul 'Energy consumption per hour': alegi ziua din calendar și un dispozitiv (sau toate) ca să vezi consumul pe ore."),
            new Rule(List.of("password", "forgot", "reset"),
                    List.of("parola", "am uitat", "resetez"),
                    "Passwords can be reset by an administrator. Switch the chat to 'Admin' and ask them to update your account.",
                    "Parola poate fi resetată de administrator. Treci pe tab-ul 'Admin' și cere-i să îți actualizeze contul."),
            new Rule(List.of("delete account", "remove account", "close account"),
                    List.of("sterge contul", "sterg contul", "inchid contul"),
                    "Accounts are deleted by an administrator. Switch the chat to 'Admin' and send your request.",
                    "Conturile sunt șterse de administrator. Treci pe tab-ul 'Admin' și trimite cererea."),
            new Rule(List.of("save energy", "reduce", "lower consumption", "tips"),
                    List.of("economis", "reduc", "sfaturi", "scad consumul"),
                    "Tips: turn off devices in standby, run heavy appliances outside 17:00-22:00 (peak hours), and watch the hourly chart for unusual spikes.",
                    "Sfaturi: oprește aparatele din standby, folosește aparatele mari în afara orelor 17-22 (vârf de consum) și urmărește graficul pentru creșteri neobișnuite."),
            new Rule(List.of("simulator", "smart meter", "sensor", "measurement"),
                    List.of("senzor", "contor", "masurator"),
                    "Smart meters send a measurement every 10 minutes; the monitoring service adds them up into hourly totals that you see in the chart.",
                    "Contoarele trimit o măsurătoare la fiecare 10 minute; serviciul de monitorizare le adună pe ore și le vezi în grafic."),
            new Rule(List.of("admin", "human", "operator", "real person", "support agent"),
                    List.of("administrator", "om ", "persoana reala", "operator"),
                    "To talk to an administrator, switch the chat target from 'Bot' to 'Admin' and write your message.",
                    "Ca să vorbești cu un administrator, treci din 'Bot' pe 'Admin' și scrie mesajul."),
            new Rule(List.of("thank"),
                    List.of("multumesc", "mersi", "ms "),
                    "You're welcome! Anything else I can help with?",
                    "Cu plăcere! Te mai pot ajuta cu ceva?"),
            new Rule(List.of("bye", "goodbye"),
                    List.of("la revedere", "pa ", "pa pa"),
                    "Goodbye! Have an energy-efficient day.",
                    "La revedere! O zi cu consum redus!")
    );

    public Optional<String> answer(String message) {
        String text = normalize(message);
        for (Rule r : rules) {
            if (matches(r.ro(), text)) return Optional.of(r.answerRo());   // intai romana
            if (matches(r.en(), text)) return Optional.of(r.answerEn());
        }
        return Optional.empty();
    }

    // cuvantul cheie trebuie sa inceapa la inceput de cuvant ("hi " nu se potriveste in "this")
    private static boolean matches(List<String> keywords, String text) {
        return keywords.stream().anyMatch(k -> text.contains(" " + k));
    }

    // litere mici, fara diacritice si punctuatie, cu spatiu la inceput si la final
    private static String normalize(String s) {
        String n = Normalizer.normalize(s.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return " " + n.replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim() + " ";
    }
}