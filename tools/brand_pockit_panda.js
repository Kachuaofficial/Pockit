const fs = require("fs");
const path = require("path");
const sharp = require("sharp");

const [sourcePath, svgOutputPath, pngOutputPath] = process.argv.slice(2);

if (!sourcePath || !svgOutputPath || !pngOutputPath) {
  throw new Error("Usage: node brand_pockit_panda.js <source.svg> <output.svg> <output.png>");
}

const palette = new Map([
  ["#232333", "#2F2931"], // Pockit cocoa outline
  ["#343C47", "#453B47"],
  ["#777782", "#78717A"],
  ["#FF0068", "#FF5F8F"], // Pockit pink
  ["#62CC40", "#79DFC0"], // Pockit mint highlights
  ["#2AA737", "#20B889"],
  ["#81B128", "#5BC9A6"],
]);

let svg = fs.readFileSync(sourcePath, "utf8");

// The stock illustration uses a full-bleed cyan rectangle. Pockit surfaces
// supply their own background, so keep the mascot reusable and transparent.
svg = svg.replace(
  /\s*<g>\s*<rect style="fill:#67E9FF;" width="4000" height="4000"\s*\/>\s*<\/g>/,
  ""
);

for (const [from, to] of palette) {
  svg = svg.replaceAll(from, to);
}

fs.mkdirSync(path.dirname(svgOutputPath), { recursive: true });
fs.mkdirSync(path.dirname(pngOutputPath), { recursive: true });
fs.writeFileSync(svgOutputPath, svg);

sharp(Buffer.from(svg), { density: 144 })
  .trim({ background: { r: 0, g: 0, b: 0, alpha: 0 } })
  .resize(768, 768, { fit: "contain", background: { r: 0, g: 0, b: 0, alpha: 0 } })
  .png({ compressionLevel: 9, adaptiveFiltering: true })
  .toFile(pngOutputPath)
  .then(() => console.log(`Created ${pngOutputPath}`));
