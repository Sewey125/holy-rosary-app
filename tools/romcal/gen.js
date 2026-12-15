// Generates the liturgical calendar (India) for the app from Romcal, with the Latin title of each
// day in the style of the Missale Romanum ("Dominica III Adventus", "Feria II hebdomadae XV per annum").
const Romcal = require('romcal');

const FEASTS = {
  maryMotherOfGod: 'Sollemnitas Sanctae Dei Genetricis Mariae',
  epiphany: 'In Epiphania Domini',
  baptismOfTheLord: 'In Baptismate Domini',
  presentationOfTheLord: 'In Praesentatione Domini',
  josephHusbandOfMary: 'S. Ioseph, Sponsi Beatae Mariae Virginis',
  annunciation: 'In Annuntiatione Domini',
  ashWednesday: 'Feria IV Cinerum',
  palmSunday: 'Dominica in Palmis de Passione Domini',
  holyThursday: 'Feria V in Cena Domini',
  goodFriday: 'Feria VI in Passione Domini',
  holySaturday: 'Sabbato Sancto',
  easter: 'Dominica Paschae in Resurrectione Domini',
  easterMonday: 'Feria II infra octavam Paschae',
  easterTuesday: 'Feria III infra octavam Paschae',
  easterWednesday: 'Feria IV infra octavam Paschae',
  easterThursday: 'Feria V infra octavam Paschae',
  easterFriday: 'Feria VI infra octavam Paschae',
  easterSaturday: 'Sabbato infra octavam Paschae',
  divineMercySunday: 'Dominica II Paschae seu de Divina Misericordia',
  saintMarkTheEvangelist: 'S. Marci, Evangelistae',
  ascension: 'In Ascensione Domini',
  pentecostSunday: 'Dominica Pentecostes',
  trinitySunday: 'Sanctissimae Trinitatis',
  corpusChristi: 'Sanctissimi Corporis et Sanguinis Christi',
  sacredHeartOfJesus: 'Sacratissimi Cordis Iesu',
  immaculateHeartOfMary: 'Immaculati Cordis Beatae Mariae Virginis',
  birthOfJohnTheBaptist: 'In Nativitate S. Ioannis Baptistae',
  peterAndPaulApostles: 'Ss. Petri et Pauli, Apostolorum',
  saintThomasTheApostle: 'S. Thomae, Apostoli',
  saintMaryMagdalene: 'S. Mariae Magdalenae',
  saintBridgetOfSwedenReligious: 'S. Birgittae, Religiosae, Europae Patronae',
  saintJamesApostle: 'S. Iacobi, Apostoli',
  transfiguration: 'In Transfiguratione Domini',
  saintLawrenceOfRomeDeaconAndMartyr: 'S. Laurentii, Diaconi et Martyris',
  assumption: 'In Assumptione Beatae Mariae Virginis',
  saintBartholomewTheApostle: 'S. Bartholomaei, Apostoli',
  saintTeresaOfCalcuttaReligious: 'S. Teresiae de Calcutta, Religiosae',
  birthOfTheBlessedVirginMary: 'In Nativitate Beatae Mariae Virginis',
  theExaltationOfTheHolyCross: 'In Exaltatione Sanctae Crucis',
  saintMatthewApostleAndEvangelist: 'S. Matthaei, Apostoli et Evangelistae',
  saintsMichaelGabrielAndRaphaelArchangels: 'Ss. Michaelis, Gabrielis et Raphaelis, Archangelorum',
  saintsSimonAndJudeApostles: 'Ss. Simonis et Iudae, Apostolorum',
  allSaints: 'Omnium Sanctorum',
  allSouls: 'In Commemoratione Omnium Fidelium Defunctorum',
  dedicationOfTheLateranBasilica: 'In Dedicatione Basilicae Lateranensis',
  christTheKing: 'D. N. Iesu Christi Universorum Regis',
  saintAndrewTheApostle: 'S. Andreae, Apostoli',
  saintFrancisXavierPriest: 'S. Francisci Xavier, Presbyteri',
  immaculateConception: 'In Conceptione Immaculata Beatae Mariae Virginis',
  christmas: 'In Nativitate Domini',
  saintStephenTheFirstMartyr: 'S. Stephani, Protomartyris',
  holyFamily: 'S. Familiae Iesu, Mariae et Ioseph',
  holyInnocentsMartyrs: 'Ss. Innocentium, Martyrum',
  conversionOfSaintPaulApostle: 'In Conversione S. Pauli, Apostoli',
  saintsPhilipAndJamesApostles: 'Ss. Philippi et Iacobi, Apostolorum',
  saintMatthiasTheApostle: 'S. Matthiae, Apostoli',
  visitationOfTheBlessedVirginMary: 'In Visitatione Beatae Mariae Virginis',
  saintLukeTheEvangelist: 'S. Lucae, Evangelistae',
  saintJohnTheApostleAndEvangelist: 'S. Ioannis, Apostoli et Evangelistae',
  chairOfSaintPeterApostle: 'In Cathedra S. Petri, Apostoli',
};

const ROMAN = ['', 'I', 'II', 'III', 'IV', 'V', 'VI', 'VII', 'VIII', 'IX', 'X', 'XI', 'XII', 'XIII', 'XIV', 'XV', 'XVI', 'XVII',
  'XVIII', 'XIX', 'XX', 'XXI', 'XXII', 'XXIII', 'XXIV', 'XXV', 'XXVI', 'XXVII', 'XXVIII', 'XXIX', 'XXX', 'XXXI', 'XXXII', 'XXXIII', 'XXXIV'];
const SEASON = { 'Advent': 'Adventus', 'Lent': 'Quadragesimae', 'Easter': 'Paschae', 'Ordinary Time': 'per annum', 'Christmas': 'post Nativitatem' };
const FERIA = { Monday: 'Feria II', Tuesday: 'Feria III', Wednesday: 'Feria IV', Thursday: 'Feria V', Friday: 'Feria VI', Saturday: 'Sabbato' };
const WEEKDAYS = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
const MONTHS = ['ianuarii', 'februarii', 'martii', 'aprilis', 'maii', 'iunii', 'iulii', 'augusti', 'septembris', 'octobris', 'novembris', 'decembris'];

/** [season, week] for a feria or Sunday name, e.g. "Friday of the 3rd week of Advent" -> ['Advent', 3]. */
function weekOf(name) {
  let m = name.match(/^(\w+) of the (\d+)\w\w week of (Advent|Lent|Easter|Ordinary Time)$/);
  if (m) return [m[3], +m[2]];
  m = name.match(/^(\d+)\w\w Sunday (?:of|in) (Advent|Lent|Easter|Ordinary Time)$/);
  if (m) return [m[2], +m[1]];
  return null;
}

function latinFor(d, date, weekday, around) {
  if (FEASTS[d.key]) return FEASTS[d.key];
  const name = d.name;
  let m = name.match(/^(\d+)\w\w Sunday (?:of|in) (Advent|Lent|Easter|Ordinary Time)$/);
  if (m) return `Dominica ${ROMAN[+m[1]]} ${SEASON[m[2]]}`;
  m = name.match(/^(\d+)\w\w Sunday after Christmas$/);
  if (m) return `Dominica ${ROMAN[+m[1]]} post Nativitatem`;
  m = name.match(/^(\w+) after Ash Wednesday$/);
  if (m) return `${FERIA[m[1]]} post Cineres`;
  m = name.match(/^(\w+) of Holy Week$/);
  if (m) return `${FERIA[m[1]]} Hebdomadae Sanctae`;
  // 17-24 December: the days before Christmas are named by their date
  if (date.slice(5, 7) === '12' && +date.slice(8) >= 17 && +date.slice(8) <= 24 && weekday !== 'Sunday')
    return `Die ${+date.slice(8)} ${MONTHS[11]}`;
  const w = weekOf(name) || around;
  if (w && weekday !== 'Sunday') {
    const [season, week] = w;
    return `${FERIA[weekday]} hebdomadae ${ROMAN[week]} ${season === 'Lent' ? 'Quadragesimae' : SEASON[season]}`;
  }
  if (d.data.season && /Christmas/.test(d.data.season.value)) return `${weekday === 'Sunday' ? 'Dominica' : FERIA[weekday]} tempore Nativitatis`;
  return '';
}

const out = {};
const years = process.argv.slice(2).map(Number);
for (const year of years) {
  const days = Romcal.calendarFor({ year, country: 'india', locale: 'en' });
  const byDate = {};
  for (const d of days) { const k = d.moment.slice(0, 10); if (!byDate[k]) byDate[k] = d; }
  const dates = Object.keys(byDate).sort();
  let last = null; // the last [season, week, date] seen, for weeks made up only of saints' days
  const sundayBefore = (date) => { const t = new Date(date + 'T12:00:00Z'); return t.getTime() - t.getUTCDay() * 86400000; };
  dates.forEach((date, i) => {
    const d = byDate[date];
    const weekday = WEEKDAYS[new Date(date + 'T12:00:00Z').getUTCDay()];
    // A saint's day keeps the week of the season it falls in: borrow it from a neighbouring weekday.
    let around = null;
    const dow = WEEKDAYS.indexOf(weekday);
    for (let j = i - dow; j <= i + (6 - dow) && !around; j++) {
      if (j !== i && dates[j]) {
        const n = byDate[dates[j]];
        const w = weekOf(n.name);
        if (w && !/Sunday/.test(n.name)) around = w;
        else if (w && WEEKDAYS.indexOf(weekday) > 0 && j < i) around = w; // the Sunday that opens the week
      }
    }
    const own = weekOf(d.name);
    if (own) last = [own[0], own[1], date];
    if (!around && !own && last && last[0] !== 'Advent' && !/Christmas/.test((d.data.season || {}).value || '')) {
      around = [last[0], last[1] + Math.round((sundayBefore(date) - sundayBefore(last[2])) / (7 * 86400000))];
    }
    out[date] = {
      n: d.name, r: d.type, c: (d.data.meta.liturgicalColor || {}).key || '', s: (d.data.season || {}).key || '',
      l: latinFor(d, date, weekday, around),
    };
  });
}
process.stdout.write(JSON.stringify(out));
