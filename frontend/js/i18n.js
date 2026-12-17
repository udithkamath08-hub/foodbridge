/**
 * FoodBridge Lightweight Multilingual Engine (frontend/js/i18n.js)
 * Supports: English (en), Hindi (hi), Kannada (kn), Tamil (ta), Spanish (es)
 */
const FoodBridgeI18n = (() => {
  const LANG_KEY = 'fb_lang';

  const LANGUAGES = [
    { code: 'en', short: 'EN', label: 'English' },
    { code: 'hi', short: 'हिं', label: 'हिन्दी (Hindi)' },
    { code: 'kn', short: 'ಕನ್', label: 'ಕನ್ನಡ (Kannada)' },
    { code: 'ta', short: 'தமி', label: 'தமிழ் (Tamil)' },
    { code: 'es', short: 'ES', label: 'Español (Spanish)' },
  ];

  const DICT = {
    en: {
      nav_home: 'Home',
      nav_food: 'Available Food',
      nav_how: 'How It Works',
      nav_safety: 'Food Safety',
      nav_about: 'About Us',
      nav_contact: 'Contact',
      nav_portal: 'My Portal',
      nav_signin: 'Sign in',
      nav_register: 'Register',
      nav_install: 'Install App',
      nav_verify: 'Verify OTP',
      nav_notifications: 'Notifications',
      nav_mark_read: 'Mark all read',
      nav_no_notifs: 'No notifications yet.',
      sb_donor_title: 'Donor Portal',
      sb_donor_dash: 'Donor Dashboard',
      sb_donor_add: 'Add Food Donation',
      sb_donor_my: 'My Donations',
      sb_donor_profile: 'Profile & Feedback',
      sb_ngo_title: 'NGO Portal',
      sb_ngo_dash: 'NGO Dashboard',
      sb_ngo_req: 'Request Food',
      sb_ngo_my_req: 'My Requests',
      sb_ngo_track: 'Donation Tracking',
      sb_ngo_profile: 'Profile & Verification',
      sb_vol_title: 'Volunteer Portal',
      sb_vol_dash: 'Volunteer Dashboard',
      sb_vol_avail: 'Available Assignments',
      sb_vol_my: 'My Assignments',
      sb_vol_profile: 'Profile & Availability',
      sb_admin_title: 'Admin Console',
      sb_admin_dash: 'Admin Dashboard',
      sb_admin_users: 'User Management',
      sb_admin_ngo: 'NGO Verification',
      sb_admin_don: 'Donation Management',
      sb_admin_req: 'Request Management',
      sb_admin_vol: 'Volunteer Management',
      sb_admin_del: 'Delivery Management',
      sb_admin_rep: 'Reports & Analytics',
      sb_safety: 'Food Safety Guidelines',
      sb_public_home: 'Public Home',
      ft_platform: 'Platform',
      ft_org: 'Organization',
      ft_contact: 'Contact Information',
      ft_desc: 'Connecting food donors, verified NGOs, and volunteer couriers to eliminate preventable food waste safely and transparently.',
      ai_placeholder: 'Ask BridgeBot anything...',
      ai_greeting: "Hi! I'm BridgeBot, your FoodBridge AI assistant. Ask me about posting surplus food, USDA FoodKeeper safety tips, live GPS routes, QR verification, or demand forecasts!",
      hero_title: 'Bridging Food Surplus with Food Needs',
      hero_cta: 'Get Started',
    },
    hi: {
      nav_home: 'होम',
      nav_food: 'उपलब्ध भोजन',
      nav_how: 'यह कैसे काम करता है',
      nav_safety: 'खाद्य सुरक्षा',
      nav_about: 'हमारे बारे में',
      nav_contact: 'संपर्क करें',
      nav_portal: 'मेरा पोर्टल',
      nav_signin: 'साइन इन',
      nav_register: 'पंजीकरण',
      nav_install: 'ऐप इंस्टॉल करें',
      nav_verify: 'OTP सत्यापन',
      nav_notifications: 'सूचनाएं',
      nav_mark_read: 'सभी पढ़ा चिह्नित करें',
      nav_no_notifs: 'अभी कोई सूचना नहीं है।',
      sb_donor_title: 'दाता पोर्टल',
      sb_donor_dash: 'दाता डैशबोर्ड',
      sb_donor_add: 'भोजन दान जोड़ें',
      sb_donor_my: 'मेरे दान',
      sb_donor_profile: 'प्रोफ़ाइल और फीडबैक',
      sb_ngo_title: 'एनजीओ पोर्टल',
      sb_ngo_dash: 'एनजीओ डैशबोर्ड',
      sb_ngo_req: 'भोजन अनुरोध करें',
      sb_ngo_my_req: 'मेरे अनुरोध',
      sb_ngo_track: 'दान ट्रैकिंग',
      sb_ngo_profile: 'प्रोफ़ाइल और सत्यापन',
      sb_vol_title: 'स्वयंसेवक पोर्टल',
      sb_vol_dash: 'स्वयंसेवक डैशबोर्ड',
      sb_vol_avail: 'उपलब्ध डिलीवरी',
      sb_vol_my: 'मेरी डिलीवरी',
      sb_vol_profile: 'प्रोफ़ाइल और उपलब्धता',
      sb_admin_title: 'एडमिन कंसोल',
      sb_admin_dash: 'एडमिन डैशबोर्ड',
      sb_admin_users: 'उपयोगकर्ता प्रबंधन',
      sb_admin_ngo: 'एनजीओ सत्यापन',
      sb_admin_don: 'दान प्रबंधन',
      sb_admin_req: 'अनुरोध प्रबंधन',
      sb_admin_vol: 'स्वयंसेवक प्रबंधन',
      sb_admin_del: 'डिलीवरी प्रबंधन',
      sb_admin_rep: 'रिपोर्ट और एनालिटिक्स',
      sb_safety: 'खाद्य सुरक्षा दिशानिर्देश',
      sb_public_home: 'मुख्य पृष्ठ',
      ft_platform: 'प्लेटफ़ॉर्म',
      ft_org: 'संस्था',
      ft_contact: 'संपर्क जानकारी',
      ft_desc: 'खाद्य दाताओं, सत्यापित एनजीओ और स्वयंसेवकों को जोड़कर भोजन की बर्बादी को सुरक्षित रूप से कम करना।',
      ai_placeholder: 'BridgeBot से कुछ भी पूछें...',
      ai_greeting: 'नमस्ते! मैं BridgeBot हूँ, आपका FoodBridge AI सहायक। भोजन दान, खाद्य सुरक्षा, QR सत्यापन या लाइव GPS के बारे में पूछें!',
      hero_title: 'अतिरिक्त भोजन को ज़रूरतमंदों से जोड़ना',
      hero_cta: 'शुरू करें',
    },
    kn: {
      nav_home: 'ಮುಖಪುಟ',
      nav_food: 'ಲಭ್ಯವಿರುವ ಆಹಾರ',
      nav_how: 'ಹೇಗೆ ಕೆಲಸ ಮಾಡುತ್ತದೆ',
      nav_safety: 'ಆಹಾರ ಸುರಕ್ಷತೆ',
      nav_about: 'ನಮ್ಮ ಬಗ್ಗೆ',
      nav_contact: 'ಸಂಪರ್ಕಿಸಿ',
      nav_portal: 'ನನ್ನ ಪೋರ್ಟಲ್',
      nav_signin: 'ಸೈನ್ ಇನ್',
      nav_register: 'ನೋಂದಣಿ',
      nav_install: 'ಆ್ಯಪ್ ಇನ್‌ಸ್ಟಾಲ್',
      nav_verify: 'OTP ಪರಿಶೀಲನೆ',
      nav_notifications: 'ಅಧಿಸೂಚನೆಗಳು',
      nav_mark_read: 'ಎಲ್ಲಾ ಓದಲಾಗಿದೆ',
      nav_no_notifs: 'ಯಾವುದೇ ಅಧಿಸೂಚನೆಗಳಿಲ್ಲ.',
      sb_donor_title: 'ದಾನಿ ಪೋರ್ಟಲ್',
      sb_donor_dash: 'ದಾನಿ ಡ್ಯಾಶ್‌ಬೋರ್ಡ್',
      sb_donor_add: 'ಆಹಾರ ದಾನ ಸೇರಿಸಿ',
      sb_donor_my: 'ನನ್ನ ದಾನಗಳು',
      sb_donor_profile: 'ಪ್ರೊಫೈಲ್ ಮತ್ತು ಪ್ರತಿಕ್ರಿಯೆ',
      sb_ngo_title: 'NGO ಪೋರ್ಟಲ್',
      sb_ngo_dash: 'NGO ಡ್ಯಾಶ್‌ಬೋರ್ಡ್',
      sb_ngo_req: 'ಆಹಾರ ವಿನಂತಿಸಿ',
      sb_ngo_my_req: 'ನನ್ನ ವಿನಂತಿಗಳು',
      sb_ngo_track: 'ದಾನ ಟ್ರ್ಯಾಕಿಂಗ್',
      sb_ngo_profile: 'ಪ್ರೊಫೈಲ್ ಮತ್ತು ಪರಿಶೀಲನೆ',
      sb_vol_title: 'ಸ್ವಯಂಸೇವಕ ಪೋರ್ಟಲ್',
      sb_vol_dash: 'ಸ್ವಯಂಸೇವಕ ಡ್ಯಾಶ್‌ಬೋರ್ಡ್',
      sb_vol_avail: 'ಲಭ್ಯವಿರುವ ಕಾರ್ಯಗಳು',
      sb_vol_my: 'ನನ್ನ ಕಾರ್ಯಗಳು',
      sb_vol_profile: 'ಪ್ರೊಫೈಲ್ ಮತ್ತು ಲಭ್ಯತೆ',
      sb_admin_title: 'ಆಡ್ಮಿನ್ ಕನ್ಸೋಲ್',
      sb_admin_dash: 'ಆಡ್ಮಿನ್ ಡ್ಯಾಶ್‌ಬೋರ್ಡ್',
      sb_admin_users: 'ಬಳಕೆದಾರರ ನಿರ್ವಹಣೆ',
      sb_admin_ngo: 'NGO ಪರಿಶೀಲನೆ',
      sb_admin_don: 'ದಾನ ನಿರ್ವಹಣೆ',
      sb_admin_req: 'ವಿನಂತಿ ನಿರ್ವಹಣೆ',
      sb_admin_vol: 'ಸ್ವಯಂಸೇವಕ ನಿರ್ವಹಣೆ',
      sb_admin_del: 'ವಿತರಣಾ ನಿರ್ವಹಣೆ',
      sb_admin_rep: 'ವರದಿಗಳು ಮತ್ತು ವಿಶ್ಲೇಷಣೆ',
      sb_safety: 'ಆಹಾರ ಸುರಕ್ಷತಾ ಮಾರ್ಗಸೂಚಿ',
      sb_public_home: 'ಸಾರ್ವಜನಿಕ ಮುಖಪುಟ',
      ft_platform: 'ವೇದಿಕೆ',
      ft_org: 'ಸಂಸ್ಥೆ',
      ft_contact: 'ಸಂಪರ್ಕ ಮಾಹಿತಿ',
      ft_desc: 'ಆಹಾರ ದಾನಿಗಳು, ಪರಿಶೀಲಿಸಿದ NGOಗಳು ಮತ್ತು ಸ್ವಯಂಸೇವಕರನ್ನು ಸಂಪರ್ಕಿಸಿ ಆಹಾರ ವ್ಯರ್ಥವನ್ನು ತಡೆಯುವುದು.',
      ai_placeholder: 'BridgeBot ಗೆ ಏನಾದರೂ ಕೇಳಿ...',
      ai_greeting: 'ನಮಸ್ಕಾರ! ನಾನು BridgeBot, ನಿಮ್ಮ FoodBridge AI ಸಹಾಯಕ. ಆಹಾರ ದಾನ, ಸುರಕ್ಷತೆ, QR ಅಥವಾ ಲೈವ್ GPS ಬಗ್ಗೆ ಕೇಳಿ!',
      hero_title: 'ಹೆಚ್ಚುವರಿ ಆಹಾರವನ್ನು ಅಗತ್ಯವಿರುವವರಿಗೆ ತಲುಪಿಸುವ ಸೇತುವೆ',
      hero_cta: 'ಪ್ರಾರಂಭಿಸಿ',
    },
    ta: {
      nav_home: 'முகப்பு',
      nav_food: 'கிடைக்கும் உணவு',
      nav_how: 'எப்படி செயல்படுகிறது',
      nav_safety: 'உணவு பாதுகாப்பு',
      nav_about: 'எங்களைப் பற்றி',
      nav_contact: 'தொடர்பு கொள்ள',
      nav_portal: 'எனது போர்டல்',
      nav_signin: 'உள்நுழைக',
      nav_register: 'பதிவு செய்க',
      nav_install: 'ஆப் நிறுவுக',
      nav_verify: 'OTP சரிபார்ப்பு',
      nav_notifications: 'அறிவிப்புகள்',
      nav_mark_read: 'அனைத்தும் படித்தவை',
      nav_no_notifs: 'அறிவிப்புகள் இல்லை.',
      sb_donor_title: 'நன்கொடையாளர் போர்டல்',
      sb_donor_dash: 'டாஷ்போர்டு',
      sb_donor_add: 'உணவு நன்கொடை சேர்',
      sb_donor_my: 'எனது நன்கொடைகள்',
      sb_donor_profile: 'சுயவிவரம் & கருத்து',
      sb_ngo_title: 'NGO போர்டல்',
      sb_ngo_dash: 'NGO டாஷ்போர்டு',
      sb_ngo_req: 'உணவு கோரிக்கை',
      sb_ngo_my_req: 'எனது கோரிக்கைகள்',
      sb_ngo_track: 'நன்கொடை கண்காணிப்பு',
      sb_ngo_profile: 'சுயவிவரம் & சரிபார்ப்பு',
      sb_vol_title: 'தன்னார்வலர் போர்டல்',
      sb_vol_dash: 'தன்னார்வலர் டாஷ்போர்டு',
      sb_vol_avail: 'கிடைக்கும் பணிகள்',
      sb_vol_my: 'எனது பணிகள்',
      sb_vol_profile: 'சுயவிவரம் & நிலை',
      sb_admin_title: 'நிர்வாக கன்சோல்',
      sb_admin_dash: 'நிர்வாக டாஷ்போர்டு',
      sb_admin_users: 'பயனர் நிர்வாகம்',
      sb_admin_ngo: 'NGO சரிபார்ப்பு',
      sb_admin_don: 'நன்கொடை நிர்வாகம்',
      sb_admin_req: 'கோரிக்கை நிர்வாகம்',
      sb_admin_vol: 'தன்னார்வலர் நிர்வாகம்',
      sb_admin_del: 'விநியோக நிர்வாகம்',
      sb_admin_rep: 'அறிக்கைகள் & பகுப்பாய்வு',
      sb_safety: 'உணவு பாதுகாப்பு வழிகாட்டி',
      sb_public_home: 'பொது முகப்பு',
      ft_platform: 'தளம்',
      ft_org: 'நிறுவனம்',
      ft_contact: 'தொடர்பு விவரம்',
      ft_desc: 'உணவு நன்கொடையாளர்கள், NGOக்கள் மற்றும் தன்னார்வலர்களை இணைத்து உணவு வீணாவதைத் தடுக்கிறது.',
      ai_placeholder: 'BridgeBot-இடம் கேளுங்கள்...',
      ai_greeting: 'வணக்கம்! நான் BridgeBot, உங்கள் FoodBridge AI உதவியாளர். உணவு நன்கொடை, பாதுகாப்பு, QR அல்லது GPS பற்றி கேளுங்கள்!',
      hero_title: 'மிகை உணவை தேவைப்படுவோருடன் இணைத்தல்',
      hero_cta: 'தொடங்கவும்',
    },
    es: {
      nav_home: 'Inicio',
      nav_food: 'Alimentos',
      nav_how: 'Cómo Funciona',
      nav_safety: 'Seguridad Alimentaria',
      nav_about: 'Nosotros',
      nav_contact: 'Contacto',
      nav_portal: 'Mi Portal',
      nav_signin: 'Iniciar sesión',
      nav_register: 'Registrarse',
      nav_install: 'Instalar App',
      nav_verify: 'Verificar OTP',
      nav_notifications: 'Notificaciones',
      nav_mark_read: 'Marcar leídas',
      nav_no_notifs: 'Sin notificaciones todavía.',
      sb_donor_title: 'Portal Donante',
      sb_donor_dash: 'Panel Donante',
      sb_donor_add: 'Publicar Donación',
      sb_donor_my: 'Mis Donaciones',
      sb_donor_profile: 'Perfil y Comentarios',
      sb_ngo_title: 'Portal ONG',
      sb_ngo_dash: 'Panel ONG',
      sb_ngo_req: 'Solicitar Alimentos',
      sb_ngo_my_req: 'Mis Solicitudes',
      sb_ngo_track: 'Rastreo en Vivo',
      sb_ngo_profile: 'Perfil y Verificación',
      sb_vol_title: 'Portal Voluntario',
      sb_vol_dash: 'Panel Voluntario',
      sb_vol_avail: 'Entregas Disponibles',
      sb_vol_my: 'Mis Entregas',
      sb_vol_profile: 'Perfil y Disponibilidad',
      sb_admin_title: 'Consola Admin',
      sb_admin_dash: 'Panel Admin',
      sb_admin_users: 'Gestión de Usuarios',
      sb_admin_ngo: 'Verificación ONG',
      sb_admin_don: 'Gestión de Donaciones',
      sb_admin_req: 'Gestión de Solicitudes',
      sb_admin_vol: 'Gestión de Voluntarios',
      sb_admin_del: 'Gestión de Entregas',
      sb_admin_rep: 'Informes y Analítica',
      sb_safety: 'Guías de Seguridad',
      sb_public_home: 'Inicio Público',
      ft_platform: 'Plataforma',
      ft_org: 'Organización',
      ft_contact: 'Información de Contacto',
      ft_desc: 'Conectamos donantes de alimentos, ONGs verificadas y voluntarios para eliminar el desperdicio alimentario de forma segura.',
      ai_placeholder: 'Pregunta a BridgeBot...',
      ai_greeting: '¡Hola! Soy BridgeBot, tu asistente IA de FoodBridge. Pregúntame sobre donaciones, seguridad alimentaria, verificación QR o pronósticos de demanda.',
      hero_title: 'Conectando Excedentes de Alimentos con Necesidades',
      hero_cta: 'Comenzar',
    },
  };

  function getLang() {
    try {
      const saved = localStorage.getItem(LANG_KEY);
      if (saved && DICT[saved]) return saved;
    } catch {}
    return 'en';
  }

  function setLang(code) {
    const valid = DICT[code] ? code : 'en';
    try { localStorage.setItem(LANG_KEY, valid); } catch {}
    if (typeof document !== 'undefined') {
      document.documentElement.lang = valid;
      applyDomTranslations();
    }
    return valid;
  }

  function t(key, fallback) {
    const lang = getLang();
    return (DICT[lang] && DICT[lang][key]) || DICT.en[key] || fallback || key;
  }

  function applyDomTranslations() {
    if (typeof document === 'undefined') return;
    document.querySelectorAll('[data-i18n]').forEach((el) => {
      const key = el.getAttribute('data-i18n');
      if (key) el.textContent = t(key, el.textContent);
    });
    document.querySelectorAll('[data-i18n-placeholder]').forEach((el) => {
      const key = el.getAttribute('data-i18n-placeholder');
      if (key) el.setAttribute('placeholder', t(key, el.getAttribute('placeholder')));
    });
    // Also translate the landing hero heading if present
    const heroH1 = document.querySelector('.fb-hero h1');
    if (heroH1 && (heroH1.textContent.includes('Bridging Food Surplus') || heroH1.dataset.fbHero === '1')) {
      heroH1.dataset.fbHero = '1';
      heroH1.textContent = t('hero_title');
    }
  }

  if (typeof document !== 'undefined') {
    document.documentElement.lang = getLang();
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', applyDomTranslations);
    } else {
      applyDomTranslations();
    }
  }

  return { LANGUAGES, getLang, setLang, t, applyDomTranslations };
})();
