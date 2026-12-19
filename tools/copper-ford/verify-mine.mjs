import fs from 'node:fs';
import zlib from 'node:zlib';
import assert from 'node:assert/strict';
import path from 'node:path';
import {decode} from './read-nbt.mjs';
const a=decode(zlib.gunzipSync(fs.readFileSync(process.argv[2])));
const margin=(a.size[0]-107)/2;
const field=new Map();
for(const b of a.blocks) {
  const [x,y,z]=b.pos;
  if(y<=17 && z>=8+margin && z<=23+margin && x>=43+margin && x<=79+margin)
    field.set([x-margin,y,z-margin].join(),a.palette[b.state].Name.slice(10));
}
const get=(x,y,z)=>field.get([x,y,z].join());
let webs=0,moss=0,lights=0;
for(let x=44;x<=78;x++)for(let z=9;z<=21;z++){
  assert.ok(get(x,7,z)&&get(x,7,z)!=='air','floor '+[x,z]);
  for(let y=8;y<=16;y++){
    const n=get(x,y,z);
    if(n==='cobweb')webs++;
    if(n?.includes('moss'))moss++;
    if(n==='lantern')lights++;
    if(x>=47&&x<=74&&z>=11&&z<=19&&y<=12)
      assert.equal(n,'air','arena '+[x,y,z]);
    if(x>=55&&x<=65&&z>=12&&z<=18)
      assert.ok(y===16 ? ['stone','andesite','tuff'].includes(n) : n==='air','ceiling '+[x,y,z]);
  }
}
for(const x of [53,72])for(const y of [9,10,11])assert.equal(get(x,y,22),'air','door '+[x,y]);
assert.equal(get(76,8,14),'crafting_table');
assert.equal(get(77,8,14),'cartography_table');
assert.ok(webs>=40 && moss>=12 && lights>=4,JSON.stringify({webs,moss,lights}));
assert.deepEqual(a.entities.map(e=>e.nbt.id).sort(),['minecraft:chest_minecart','minecraft:hopper_minecart']);
if (process.argv[3]) {
  const parts = fs.readdirSync(process.argv[3]).filter(f=>f.endsWith('.nbt'));
  const actual = [];
  for (const file of parts) {
    const [cx,cz] = file.slice(0,-4).split('_').map(Number);
    const tile=decode(zlib.gunzipSync(fs.readFileSync(path.join(process.argv[3],file))));
    for (const cart of tile.entities) {
      const [x,y,z] = cart.blockPos;
      const rail=tile.blocks.find(b=>b.pos[0]===x && b.pos[1]===y && b.pos[2]===z);
      assert.equal(tile.palette[rail?.state]?.Name,'minecraft:rail',file);
      for(const field of ['blockPos','pos']) {
        cart[field][0]+=cx*16;
        cart[field][2]+=cz*16;
      }
      actual.push(cart);
    }
  }
  const order = (p,q)=>p.nbt.id.localeCompare(q.nbt.id);
  assert.deepEqual(actual.sort(order),a.entities.sort(order));
}
console.log('Arena OK',a.size,{webs,moss,lights});
