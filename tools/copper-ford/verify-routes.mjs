import fs from 'node:fs';
import zlib from 'node:zlib';
import { decode } from './read-nbt.mjs';
const template = decode(zlib.gunzipSync(fs.readFileSync(process.argv[2])));
const code = fs.readFileSync(new URL('PlotVillageLandscape.java', import.meta.url), 'utf8');
const blocks = new Map();
for (const block of template.blocks) {
  if (block.pos[1] >= 34 && block.pos[1] <= 50) blocks.set(block.pos.join(), template.palette[block.state].Name.slice(10));
}
const get = (x,y,z) => blocks.get([x,y,z].join()) ?? 'air';
const writable = name => /^(air|grass_block|dirt|coarse_dirt|dirt_path|.*_log|.*_leaves)$/.test(name);
const clear = name => writable(name) || /^(grass|tall_grass|fern|large_fern|dandelion|poppy|azure_bluet|cornflower|moss_carpet)$/.test(name);
for (const name of ['MINE','MINE_ENTRANCE','SOUTH']) {
  const group = code.match(new RegExp(name + ' = \\{([\\s\\S]*?)\\};'))[1];
  const nodes = Array.from(group.matchAll(/\{(\d+), (\d+), (\d+)\}/g), match => match.slice(1).map(Number));
  const centers = new Map();
  const plan = new Map();
  for (let i = 1; i < nodes.length; i++) {
    const a = nodes[i - 1], b = nodes[i];
    const distance = Math.max(Math.abs(b[0]-a[0]), Math.abs(b[1]-a[1]));
    for (let step = 0; step <= distance; step++) {
      const [x,z,y] = a.map((value,index)=>Math.round(value+(b[index]-value)*step/distance));
      centers.set([x,y,z].join(), [x,y,z]);
      const lateral = a[1] === b[1] ? [[0,0],[0,1]] : [[-1,0],[0,0],[1,0]];
      for (const [dx,dz] of lateral) plan.set([x+dx,y,z+dz].join(), [x+dx,y,z+dz]);
    }
  }
  for (const [x,y,z] of plan.values()) {
    if (z !== 127 && !writable(get(x,y,z))) continue;
    blocks.set([x,y,z].join(), 'dirt_path');
    for (let top=y+1;top<=y+(z===127?6:2);top++) {
      if (z===127 || clear(get(x,top,z))) blocks.set([x,top,z].join(),'air');
    }
  }
  const obstacles = [...centers.values()].filter(([x,y,z])=>[get(x,y+1,z), get(x,y+2,z)].some(block=>! /^(air|rail|powered_rail|moss_carpet)$/.test(block)));
  if (obstacles.length) {
    console.log(name, obstacles.map(([x,y,z]) => [[x,y,z],get(x,y,z),get(x,y+1,z),get(x,y+2,z)]));
    process.exitCode=1;
  }
  if (name!=='MINE_ENTRANCE') {
    const [x,z,y]=nodes.at(-1);
    if (z!==127 || [-1,0,1].some(dx=>get(x+dx,y+1,z)!=='air'||get(x+dx,y+2,z)!=='air')) throw new Error('Blocked gate: '+name);
  }
  if (!obstacles.length) console.log(name+': '+centers.size+' clear route columns');
}
