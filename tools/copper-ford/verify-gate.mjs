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
for(let z=d?130:127;z>=107;z--){
    const y=z>=119?40:41;
    const center=z===107?45:z>=118||z===108?44:43;
    for(let x=center-1;x<=(z===107?49:center+1);x++){
        assert.ok(['minecraft:dirt_path','minecraft:coarse_dirt'].includes(at(x,y,z)), 'trail '+[x,y,z]);
        for(let h=1;h<=3;h++)assert.equal(at(x,y+h,z),'minecraft:air','clearance '+[x,y+h,z]);
    }
}
for(const x of [42,46])assert.ok(at(x,42,127) && at(x,42,127)!=='minecraft:air','gate sides');
console.log('Direct placement: south gate and approach clear');
