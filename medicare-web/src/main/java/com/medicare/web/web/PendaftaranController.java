package com.medicare.web.web;

import com.medicare.web.db.Database;
import com.medicare.web.model.AntreanPoli;
import com.medicare.web.model.AntreanSaya;
import com.medicare.web.model.HasilPendaftaran;
import com.medicare.web.model.PasienLama;
import com.medicare.web.model.PendaftaranForm;
import com.medicare.web.model.Poli;
import com.medicare.web.model.StatusPendaftaran;
import com.medicare.web.service.InformasiService;
import com.medicare.web.service.PendaftaranService;
import com.medicare.web.service.ValidasiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Map;

@Controller
public class PendaftaranController {

    private final PendaftaranService service;
    private final InformasiService info;
    private final Database database;
    private final String adminPassword;

    public PendaftaranController(PendaftaranService service,
                                 InformasiService info,
                                 Database database,
                                 @Value("${app.admin.password:admin123}") String adminPassword) {
        this.service = service;
        this.info = info;
        this.database = database;
        this.adminPassword = adminPassword;
    }

    // ---------------- Beranda ----------------

    @GetMapping("/")
    public String index(Model model) {
        List<AntreanPoli> ringkasan = info.ringkasanAntrean();
        model.addAttribute("poliList", service.daftarPoli());
        model.addAttribute("ringkasan", ringkasan);
        model.addAttribute("sorotan", info.sorotan(ringkasan));
        return "index";
    }

    // ---------------- Pendaftaran ----------------

    @GetMapping("/daftar")
    public String form(@RequestParam(name = "poli", required = false) String poli, Model model) {
        PendaftaranForm form = new PendaftaranForm();
        if (poli != null) {
            try {
                form.setPoli(Poli.valueOf(poli).name());
            } catch (IllegalArgumentException ignored) {
                // poli tidak dikenal: biarkan default
            }
        }
        model.addAttribute("form", form);
        model.addAttribute("poliList", service.daftarPoli());
        model.addAttribute("dokterSemua", info.semuaDokter());
        return "daftar";
    }

    @PostMapping("/daftar")
    public String kirim(@ModelAttribute("form") PendaftaranForm form,
                        Model model,
                        HttpServletRequest request) {
        try {
            HasilPendaftaran hasil = service.daftar(form, request.getRemoteAddr());
            return "redirect:/sukses/" + hasil.getKodeTiket();
        } catch (ValidasiException e) {
            model.addAttribute("error", e.getMessage());
        } catch (IllegalStateException e) {
            model.addAttribute("error", "Maaf, pendaftaran gagal disimpan. " + e.getMessage());
        }
        model.addAttribute("poliList", service.daftarPoli());
        model.addAttribute("dokterSemua", info.semuaDokter());
        return "daftar";
    }

    @GetMapping("/sukses/{kode}")
    public String sukses(@PathVariable("kode") String kode, Model model) {
        StatusPendaftaran p = service.cariByKode(kode);
        if (p == null) {
            return "redirect:/cek";
        }
        model.addAttribute("p", p);
        return "sukses";
    }

    // ---------------- Jadwal dokter ----------------

    @GetMapping("/jadwal")
    public String jadwal(@RequestParam(name = "poli", required = false) String poli, Model model) {
        String filter = null;
        if (poli != null && !poli.isBlank()) {
            try {
                filter = Poli.valueOf(poli).name();
            } catch (IllegalArgumentException ignored) {
                // filter tidak dikenal: tampilkan semua
            }
        }
        model.addAttribute("poliList", service.daftarPoli());
        model.addAttribute("poliAktif", filter);
        model.addAttribute("jadwalList", info.jadwalDokter(filter));
        return "jadwal";
    }

    // ---------------- Live antrean ----------------

    @GetMapping("/antrean")
    public String antrean(Model model) {
        isiHalamanAntrean(model, null, null);
        return "antrean";
    }

    @PostMapping("/antrean")
    public String cekAntrean(@RequestParam(name = "kata", required = false) String kata, Model model) {
        isiHalamanAntrean(model, kata, info.cariAntreanSaya(kata));
        return "antrean";
    }

    private void isiHalamanAntrean(Model model, String kata, AntreanSaya hasil) {
        model.addAttribute("ringkasan", info.ringkasanAntrean());
        model.addAttribute("kata", kata == null ? "" : kata.trim());
        model.addAttribute("antreanSaya", hasil);
    }

    // ---------------- Cek status pendaftaran ----------------

    @GetMapping("/cek")
    public String cekForm() {
        return "cek";
    }

    @PostMapping("/cek")
    public String cek(@RequestParam(name = "kata", required = false) String kata, Model model) {
        List<StatusPendaftaran> hasil = service.cariStatus(kata);
        model.addAttribute("kata", kata == null ? "" : kata.trim());
        model.addAttribute("hasil", hasil);
        return "cek";
    }

    // ---------------- API untuk halaman (dipanggil JavaScript) ----------------

    /** Data live antrean untuk pembaruan otomatis tanpa reload. */
    @GetMapping("/api/antrean")
    @ResponseBody
    public List<AntreanPoli> apiAntrean() {
        return info.ringkasanAntrean();
    }

    /** Cari pasien lama untuk mengisi otomatis form pendaftaran. */
    @GetMapping("/api/pasien")
    @ResponseBody
    public ResponseEntity<PasienLama> apiPasien(
            @RequestParam(name = "nik", required = false) String nik,
            @RequestParam(name = "rm", required = false) String rm,
            @RequestParam(name = "hp", required = false) String hp) {
        PasienLama pasien = info.cariPasienLama(nik, rm, hp);
        return pasien == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(pasien);
    }

    // ---------------- Halaman admin (opsional) ----------------

    @GetMapping("/admin")
    public String admin(HttpSession session, Model model) {
        if (session.getAttribute("admin") == null) {
            return "admin-login";
        }
        model.addAttribute("daftar", service.semuaPendaftaran());
        return "admin";
    }

    @PostMapping("/admin/login")
    public String login(@RequestParam("password") String password, HttpSession session, Model model) {
        if (adminPassword.equals(password)) {
            session.setAttribute("admin", Boolean.TRUE);
            return "redirect:/admin";
        }
        model.addAttribute("error", "Password salah.");
        return "admin-login";
    }

    @PostMapping("/admin/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }

    // ---------------- Utilitas ----------------

    @GetMapping("/health")
    @ResponseBody
    public Map<String, Object> health() {
        return Map.of(
                "ok", true,
                "database", database.getFile().toString(),
                "aplikasi", "medicare-web"
        );
    }
}
