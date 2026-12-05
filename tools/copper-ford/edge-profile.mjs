import fs from 'node:fs';
import zlib from 'node:zlib';
import { decode } from './read-nbt.mjs';
const [input, output, waterOutput] = process.argv.slice(2);
const template = decode(zlib.gunzipSync(fs.readFileSync(input)));
const [width, , length] = template.size;
const edges = Array.from({length: 4}, (_, index) => Array(index < 2 ? length : width).fill(-1));
const water = edges.map(edge => edge.slice());
const natural = /^minecraft:(grass_block|dirt|coarse_dirt|podzol|stone|sand|red_sand|sandstone|gravel|clay|mud|snow_block)$/;
for (const block of template.blocks) {
  const [x, y, z] = block.pos;
  if (x !== 0 && x !== width - 1 && z !== 0 && z !== length - 1) continue;
  const name = template.palette[block.state].Name;
  const profiles = name === 'minecraft:water' ? water : natural.test(name) ? edges : null;
  if (!profiles) continue;
  if (x === 0) profiles[0][z] = Math.max(profiles[0][z], y);
  if (x === width - 1) profiles[1][z] = Math.max(profiles[1][z], y);
  if (z === 0) profiles[2][x] = Math.max(profiles[2][x], y);
  if (z === length - 1) profiles[3][x] = Math.max(profiles[3][x], y);
}
fs.writeFileSync(output, edges.map(edge => edge.map(height => height < 0 ? 35 : height).join(' ')).join('\n') + '\n');
fs.writeFileSync(waterOutput, water.map(edge => edge.join(' ')).join('\n') + '\n');
console.log(edges.map(edge => ({columns: edge.length, missing: edge.filter(height => height < 0).length})));

if (process.argv[5]) {
  // A low branch, trunk or masonry limits the whole neighbouring slope, avoiding isolated pits.
  const ceiling = Array.from({length}, () => Array(width).fill(template.size[1]));
  const soil = ceiling.map(row => row.map(() => -1));
  for (const {pos: [x,y,z], state} of template.blocks) {
    const id = template.palette[state].Name;
    if (natural.test(id) || /^minecraft:(andesite|diorite|granite|.*_ore)$/.test(id)) soil[z][x] = Math.max(soil[z][x], y);
  }
  for (const {pos: [x,y,z], state} of template.blocks) {
    if (y <= soil[z][x]) continue;
    const id = template.palette[state].Name;
    if (/^minecraft:(air|cave_air|grass|tall_grass|fern|dandelion|oxeye_daisy|cornflower|poppy|azure_bluet)$/.test(id)) continue;
    ceiling[z][x] = Math.min(ceiling[z][x], y - 1);
  }
  const rows = [];
  for (let z=40; z<=123; z++) {
    const row = [];
    for (let x=0; x<23; x++) {
      let cap = ceiling[z][x];
      for (let zz=Math.max(0,z-14); zz<=Math.min(length-1,z+14); zz++)
        for (let xx=Math.max(0,x-14); xx<=Math.min(width-1,x+14); xx++)
          cap = Math.min(cap, ceiling[zz][xx] + Math.floor(Math.hypot(x-xx,z-zz)*0.8));
      row.push(cap);
    }
    rows.push(row.join(' '));
  }
  fs.writeFileSync(process.argv[5], rows.join('\n')+'\n');
}

if (process.argv[6]) {
  const ground = Array.from({length}, () => Array(width).fill(-1));
  for (const {pos: [x, y, z], state} of template.blocks) {
    const id = template.palette[state].Name;
    if (natural.test(id) || /^minecraft:(andesite|diorite|granite|.*_ore)$/.test(id)) {
      ground[z][x] = Math.max(ground[z][x], y);
    }
  }
  fs.writeFileSync(process.argv[6], ground.map(row => row.map(y => y < 0 ? 34 : y).join(' ')).join('\n') + '\n');
}
