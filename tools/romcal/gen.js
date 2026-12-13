// Generates the liturgical calendar (India, English) for the app from Romcal.
const Romcal = require('romcal');
const out = {};
const years = process.argv.slice(2).map(Number);
for (const year of years) {
  const days = Romcal.calendarFor({ year, country: 'india', locale: 'en' });
  for (const d of days) {
    const date = d.moment.slice(0, 10);
    const entry = { n: d.name, r: d.type, c: (d.data.meta.liturgicalColor || {}).key || '', s: (d.data.season || {}).key || '' };
    // Keep the highest-ranked celebration per day (Romcal lists the day's celebration first).
    if (!out[date]) out[date] = entry;
  }
}
process.stdout.write(JSON.stringify(out));
