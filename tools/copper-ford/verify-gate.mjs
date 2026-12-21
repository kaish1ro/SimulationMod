import assert from 'node:assert/strict';
import fs from 'node:fs';
import {gunzipSync} from 'node:zlib';
import {decode} from './read-nbt.mjs';

// Inspect the actual hand-placed template, without simulating finish().
const t=decode(gunzipSync(fs.readFileSync(process.argv[2])));
const d=process.argv[3]==='core'?0:16;
assert.deepEqual(t.size,[107+d*2,74,128+d*2]);
const cells=new Map();
for(const b of t.blocks){
    const [x,y,z]=b.pos;
    if(x>=41+d && x<=51+d && z>=106+d && z<=130+d && y>=40 && y<=46)
        cells.set([x-d,y,z-d].join(),t.palette[b.state].Name);
}
const at=(x,y,z)=>cells.get([x,y,z].join());
for(let x=43;x<=45;x++){
    for(let y=41;y<=43;y++)
        assert.match(at(x,y,127)??'',/^minecraft:(stone_bricks|andesite|stone|cobblestone|gravel|.*_wall)$/, 'wall '+[x,y,127]);
}
for(let x=42;x<=49;x++) for(let z=107;z<=(d?130:127);z++)
    for(let y=40;y<=41;y++)
        assert.ok(!['minecraft:dirt_path','minecraft:coarse_dirt'].includes(at(x,y,z)), 'dead-end trail '+[x,y,z]);
assert.doesNotMatch(fs.readFileSync(new URL('PlotVillageLandscape.java',import.meta.url),'utf8'), /trail\([^;]*SOUTH/);
console.log('South wall intact, no dead-end trail');
