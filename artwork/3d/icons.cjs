// Bake SVGs once with local Playwright Chromium. The APK only decodes small transparent WebPs.
const { chromium } = require('playwright')
const fs = require('node:fs')
const path = require('node:path')
const palette = {
  orange: ['#fff3c1','#ffab53','#ff6c26','#bc341a'],
  mint: ['#d8fff0','#59ebc6','#08b18c','#006465'],
  blue: ['#c8ffff','#5acaff','#2871ef','#1e399d'],
  white: ['#ffffff','#ffffff','#e2f0ff','#90aac5'],
  navy: ['#587a97','#314e72','#172c48','#081729'],
  glass: ['#efffff','#bbfbff','#72d5ef','#4382be']
}
function glaze(name, stops) {
  return `<radialGradient id="${name}" cx=".28" cy=".15" r=".92">
    ${stops.map((color,i)=>`<stop offset="${[0,.28,.68,1][i]}" stop-color="${color}"/>`).join('')}
    </radialGradient>`
}
const rim = 'stroke="url(#rim)" stroke-width="1.8"'
const pill = `<g transform="rotate(-40)">
  <rect x="-25" y="-9" width="50" height="22" rx="11" fill="#933a22" opacity=".62"/>
  <rect x="-25" y="-11" width="50" height="22" rx="11" fill="url(#white)" ${rim}/>
  <path d="M0 -11H14a11 11 0 0 1 0 22H0Q-5 0 0 -11" fill="url(#orange)" ${rim}/>
  <rect x="-18" y="-8" width="34" height="4" rx="2" fill="#fff" opacity=".75"/></g>`
const cross = 'M-6 -17H6V-6H17V6H6V17H-6V6H-17V-6H-6Z'
const art = {
  scan_rx: `<g transform="rotate(-12 62 64)">
    <rect x="27" y="18" width="73" height="91" rx="12" fill="#61859e"/>
    <rect x="23" y="13" width="73" height="91" rx="12" fill="url(#white)" ${rim}/>
    <path d="M72 13H82Q96 13 96 27V38Z" fill="#a9c9df"/>
    <path d="M72 13L96 37H82Q72 37 72 27Z" fill="url(#glass)" ${rim}/>
    <text x="31" y="48" font-family="serif" font-weight="bold" font-size="32" fill="#214361">℞</text>
    <path d="M36 60H80M36 72H73M36 84H54" stroke="#86aaca" stroke-width="5" stroke-linecap="round"/>
    <path d="M22 36H96L107 69H11Z" fill="url(#beam)"/>
    <rect x="9" y="64" width="100" height="8" rx="4" fill="url(#mint)" ${rim}/>
    <path d="M15 66H103" stroke="white" stroke-width="2"/></g>
    <g transform="translate(91 88)">${pill}</g>`,
  track_health: `<g transform="rotate(-9 64 61)">
    <rect x="15" y="26" width="102" height="82" rx="23" fill="#6f92af"/>
    <rect x="12" y="19" width="102" height="83" rx="23" fill="url(#white)" ${rim}/>
    <rect x="20" y="27" width="86" height="60" rx="16" fill="url(#navy)" ${rim}/>
    <path d="M21 63V44Q21 28 39 28H94Z" fill="#ecffff" opacity=".12"/>
    <g fill="none" stroke-linecap="round" stroke-linejoin="round">
    <path d="M27 60H44L52 41L64 76L75 52L81 60H99" stroke="#10253f" stroke-width="9"/>
    <path d="M27 58H44L52 39L64 74L75 50L81 58H99" stroke="url(#orange)" stroke-width="8"/>
    <path d="M27 56H43L52 37L64 72L75 48L81 56H99" stroke="#fffeeb" stroke-width="2"/></g>
    <circle cx="92" cy="94" r="4" fill="url(#mint)"/>
    <path d="M35 94H64" stroke="#a0b7d1" stroke-width="4" stroke-linecap="round"/></g>`,
  medicines: `<g transform="rotate(11 61 61)">
    <rect x="25" y="27" width="68" height="79" rx="20" fill="url(#white)" ${rim}/>
    <ellipse cx="59" cy="31" rx="31" ry="7" fill="#5682a0" opacity=".4"/>
    <rect x="28" y="10" width="62" height="23" rx="7" fill="url(#orange)" ${rim}/>
    <path d="M37 16V27M44 16V27M51 16V27M58 16V27M65 16V27M72 16V27M79 16V27" stroke="#ffffff" opacity=".44" stroke-width="3" stroke-linecap="round"/>
    <path d="M25 49Q59 55 93 49V85Q59 91 25 85Z" fill="url(#orange)"/>
    <path d="${cross}" transform="translate(58 68) scale(.8)" fill="url(#white)" ${rim}/>
    <rect x="32" y="41" width="8" height="49" rx="4" fill="white" opacity=".46"/></g>
    <g transform="translate(88 88) scale(1.32)">${pill}</g>`,
  lab_tests: `<g transform="translate(4 8) rotate(-21 54 66) scale(.88)">${tube('blue')}</g>
    <g transform="translate(23 0) rotate(23 61 63)">${tube('orange')}</g>`,
  health_connect: `<g transform="rotate(-9 64 60)">
    <path d="M67 13Q86 25 115 30V62Q115 95 67 117Q20 97 20 62V30Z" fill="#03766b"/>
    <path d="M62 10Q83 23 109 26V56Q109 92 62 112Q15 92 15 56V26Q40 23 62 10Z" fill="url(#mint)" ${rim}/>
    <path d="M62 19Q82 30 100 32V57Q100 86 62 103Q24 86 24 57V32Q42 30 62 19Z" fill="url(#mint)" stroke="#e6fff9" stroke-opacity=".6" stroke-width="2"/>
    <path d="${cross}" transform="translate(64 62) scale(1.45)" fill="#00766c"/>
    <path d="${cross}" transform="translate(61 57) scale(1.45)" stroke="white" stroke-linejoin="round" stroke-width="3" fill="url(#white)"/></g>`,
  bluetooth_le: `<g transform="rotate(12 64 62)">
    <rect x="27" y="13" width="80" height="101" rx="36" fill="#194cb3"/>
    <rect x="22" y="9" width="80" height="101" rx="36" fill="url(#blue)" ${rim}/>
    <path d="M28 63V45Q30 12 65 15Q87 16 95 35Z" fill="#aeeeff" opacity=".36"/>
    <g stroke-linecap="round" stroke-linejoin="round" fill="none">
    <path d="M45 46L85 81L64 96V29L85 46L45 81" stroke="#184daa" stroke-width="10"/>
    <path d="M43 43L83 78L62 93V26L83 43L43 78" stroke="url(#white)" stroke-width="9"/>
    <path d="M43 42L83 77L62 92V25L83 42L43 77" stroke="#fff" stroke-width="4"/></g></g>`,
  doctor_visit_brief: `<g transform="rotate(10 64 64)">
    <rect x="27" y="18" width="81" height="96" rx="15" fill="#964124"/>
    <rect x="22" y="14" width="81" height="96" rx="15" fill="url(#orange)" ${rim}/>
    <path d="M31 26H94V85L77 101H31Z" fill="url(#white)" ${rim}/>
    <path d="M77 101V85H94Z" fill="url(#glass)" ${rim}/>
    <rect x="41" y="10" width="43" height="21" rx="7" fill="url(#navy)" ${rim}/>
    <rect x="50" y="15" width="25" height="6" rx="3" fill="url(#white)"/>
    <path d="${cross}" transform="translate(62 51) scale(.83)" fill="url(#mint)"/>
    <path d="M43 75H82M43 86H66" stroke="#89abc6" stroke-linecap="round" stroke-width="5"/></g>`
}
function tube(color) {
  return `<rect x="37" y="18" width="37" height="93" rx="18" fill="url(#glass)" ${rim}/>
  <rect x="40" y="20" width="30" height="88" rx="15" fill="#edffff" opacity=".68"/>
  <path d="M41 57Q56 51 70 57V93A14.5 14.5 0 0 1 41 93Z" fill="url(#${color})"/>
  <ellipse cx="55" cy="57" rx="14" ry="4" fill="url(#${color})" ${rim}/>
  <rect x="43" y="34" width="5" height="60" rx="2.5" fill="white" opacity=".68"/>
  <path d="M61 41H71M61 51H71M61 70H71M61 80H71" stroke="#537b9c" stroke-width="2"/>
  <rect x="32" y="11" width="47" height="19" rx="6" fill="url(#${color})" ${rim}/>`
}
async function render() {
  const browser = await chromium.launch()
  try {
    const page = await browser.newPage()
    for (const [name,body] of Object.entries(art)) {
      for (const pastel of [false,true]) {
        const colors = {...palette}
        if (pastel) colors.orange = name === 'track_health' ? palette.mint : ['#fff3db','#ffbd96','#fa8569','#cc534f']
        const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 128 128" width="192" height="192">
          <defs>${Object.entries(colors).map(([k,v])=>glaze(k,v)).join('')}
          <linearGradient id="rim" x2=".45" y2="1"><stop stop-color="#fff"/><stop offset="1" stop-color="#fff" stop-opacity=".22"/></linearGradient>
          <linearGradient id="beam" x2="0" y2="1"><stop stop-color="#16ffcc" stop-opacity="0"/><stop offset="1" stop-color="#16ffcc" stop-opacity=".68"/></linearGradient>
          <radialGradient id="shade"><stop stop-color="${pastel?'#7965b5':'#345677'}" stop-opacity=".4"/><stop offset="1" stop-color="#3266a2" stop-opacity="0"/></radialGradient></defs>
          <ellipse cx="66" cy="110" rx="53" ry="13" fill="url(#shade)"/>${body}</svg>`
        const data = await page.evaluate(async svg=>{
          const image = new Image()
          image.src = 'data:image/svg+xml,' + encodeURIComponent(svg)
          await image.decode()
          const canvas = document.createElement('canvas')
          canvas.width = canvas.height = 192
          canvas.getContext('2d').drawImage(image,0,0)
          return canvas.toDataURL('image/webp',.97).split(',')[1]
        },svg)
        fs.writeFileSync(path.join(__dirname,'../../app/src/main/res/drawable-nodpi/medz_'+name+(pastel?'_pastel':'')+'.webp'),Buffer.from(data,'base64'))
      }
    }
  } finally {await browser.close()}
}
render()
