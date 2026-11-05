// Native-resolution bird skins and spawn-egg resources; no external art.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { png } from './native-png.mjs';

const resources=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'../src/main/resources');
const species=[
  {id:'grove_finch',name:'Grove Finch',body:0xE4B449,light:0xF3D782,shade:0xB48335,wing:0x8E713D,tip:0x665033,head:0xEBC15D,tail:0xB88D3D,belly:0xF3E3B6,beak:0xD88654,feet:0xA77A43},
  {id:'azure_swift',name:'Azure Swift',body:0x2C819F,light:0x65B2C0,shade:0x1E5577,wing:0x215C7C,tip:0x173E59,head:0x3893AE,tail:0x20536E,belly:0xD6E9DE,beak:0x293E4C,feet:0x344A56},
  {id:'dusk_owl',name:'Dusk Owl',body:0x806D93,light:0xAD98BD,shade:0x594A6A,wing:0x695675,tip:0x4F425E,head:0x8F7AA2,tail:0x705A82,belly:0xE8D9B8,beak:0xBC8B4E,feet:0xA77E4A},
  {id:'verdant_parakeet',name:'Verdant Parakeet',body:0x39934C,light:0x89CD64,shade:0x246B3D,wing:0x2D7845,tip:0x165B3A,head:0x4AAA56,tail:0x26764A,belly:0xD1DC73,beak:0xD9B15A,feet:0x837A68},
  {id:'cloud_dove',name:'Cloud Dove',body:0xF2F1E9,light:0xFFFFFF,shade:0xC2CAD3,wing:0xDEE3E8,tip:0xA6B4C3,head:0xFAF7F0,tail:0xD8E0E7,belly:0xFFF7E5,beak:0x8D8790,feet:0xCE9996},
  {id:'sable_raven',name:'Sable Raven',body:0x252A35,light:0x566278,shade:0x131822,wing:0x202735,tip:0x3E4C64,head:0x3A404E,tail:0x1D2531,belly:0x343B49,beak:0x626873,feet:0x393D47},
];
const rgba=color=>[color>>16&255,color>>8&255,color&255,255];
const mix=(a,b,t)=>((Math.round((a>>16&255)*(1-t)+(b>>16&255)*t)<<16)
  |(Math.round((a>>8&255)*(1-t)+(b>>8&255)*t)<<8)|Math.round((a&255)*(1-t)+(b&255)*t));
function skin(s) {
  const pixels=Array.from({length:64},()=>Array(64).fill(s.body));
  const fill=(x,y,w,h,color)=>{for(let row=y;row<y+h;row++)for(let col=x;col<x+w;col++)pixels[row][col]=color;};
  const feathers=(x,y,w,h,base,shadow,light)=>{
    for(let row=0;row<h;row++)for(let col=0;col<w;col++) {
      let color=base;
      if(row%3===2 && (col+(row/3|0)%2)%4===1)color=shadow;
      else if(row%3===0 && col%4===0)color=mix(base,light,.35);
      pixels[y+row][x+col]=color;
    }
  };
  feathers(0,0,22,12,s.body,s.shade,s.light);
  feathers(0,16,22,12,s.head,mix(s.head,s.shade,.45),s.light);
  feathers(24,0,14,s.id==='sable_raven'?10:9,s.wing,mix(s.wing,s.tip,.7),s.light);
  feathers(24,10,11,8,s.tip,mix(s.tip,0x202735,.25),s.wing);
  feathers(24,20,15,9,s.tail,s.tip,s.light);
  feathers(40,24,8,8,s.belly,mix(s.belly,s.body,.15),0xFFF2D5);
  fill(36,12,7,5,mix(s.head,s.light,.45));
  fill(48,0,8,8,s.beak);fill(56,0,8,8,s.feet);
  // Vanilla-style eyes are single dark texels on the head, never raised geometry.
  if(s.id==='dusk_owl') {
    const hood=0x665671,brow=0xC8BFB2,cheek=0xE5DAC3,beard=0xC9BEA9;
    // Silvered crown and quiet horizontal brows frame two small, attentive eyes.
    // Keep the facial discs painted on the skin: no rings or raised eyeballs.
    fill(4,16,5,4,hood);
    fill(5,16,3,1,mix(hood,s.light,.4));
    fill(5,19,3,1,mix(hood,brow,.45));
    fill(0,20,18,4,hood);
    const face=['bbhbb','cehec','ccncc','.vvv.'];
    const faceColors={b:brow,h:hood,c:cheek,e:0x202020,n:0xBEAC8B,v:beard};
    for(let y=0;y<4;y++)for(let x=0;x<5;x++) {
      const mark=face[y][x];
      if(mark!=='.')pixels[20+y][4+x]=faceColors[mark];
    }
    // Pale temple feathers wrap into the side UVs; darker nape feathers form a hood.
    for(const x of [2,10]){pixels[20][x]=mix(hood,brow,.55);pixels[21][x]=brow;pixels[22][x]=beard;}
    for(const x of [14,16])pixels[22][x]=mix(hood,s.light,.25);
    // An ordered, softly barred breast reads as mature plumage rather than a blank bib.
    fill(40,24,8,8,cheek);
    for(let y=24;y<32;y++)for(let x=40;x<48;x++) {
      if(y%3===1 && x%2===0)pixels[y][x]=0xA69A8D;
      else if(y%3===2)pixels[y][x]=mix(cheek,beard,.45);
    }
    fill(36,12,7,5,hood);
    fill(37,12,1,1,brow);fill(40,12,1,1,brow);
  } else if(s.id==='sable_raven') {
    // A longer corvid head uses 4x4 side UVs; keep the eyes flat and understated.
    fill(0,20,4,3,s.head);fill(8,20,4,3,s.head);
    pixels[20][1]=mix(s.head,s.light,.4);pixels[20][10]=mix(s.head,s.light,.4);
    pixels[21][1]=0x202020;pixels[21][10]=0x202020;
    for(let y=4;y<9;y+=3)fill(24,y,14,1,mix(s.wing,s.tip,.4));
  } else {
    if(s.id==='verdant_parakeet') {
      fill(0,21,3,1,mix(s.head,s.belly,.45));fill(6,21,3,1,mix(s.head,s.belly,.45));
      fill(48,4,8,4,0x8D6F2F);
    }
    if(s.id==='cloud_dove')fill(24,6,14,1,mix(s.wing,s.tip,.45));
    // The two side faces of a 3x3x3 head begin at (0,19) and (6,19).
    pixels[20][1]=0x202020;pixels[20][7]=0x202020;
  }
  return png(64,64,(x,y)=>rgba(pixels[y][x]));
}
function write(file,content) {
  const target=path.join(resources,file);fs.mkdirSync(path.dirname(target),{recursive:true});
  fs.writeFileSync(target,Buffer.isBuffer(content)?content:JSON.stringify(content,null,2)+'\n');
}
// Remove retired item assets and translations so regeneration cannot restore shedding content.
for(const dir of ['textures/item','models/item']) {
  const target=path.join(resources,'assets/birdsandflocks',dir);
  if(fs.existsSync(target))for(const name of fs.readdirSync(target))if(name.includes('_feather.'))fs.unlinkSync(path.join(target,name));
}
const langPath=path.join(resources,'assets/birdsandflocks/lang/en_us.json'),lang=JSON.parse(fs.readFileSync(langPath,'utf8'));
for(const key of Object.keys(lang))if(key.endsWith('_feather'))delete lang[key];
for(const s of species) {
  write(`assets/birdsandflocks/textures/entity/${s.id}.png`,skin(s));
  write(`assets/birdsandflocks/models/item/${s.id}_spawn_egg.json`,{parent:'minecraft:item/template_spawn_egg'});
  write(`data/birdsandflocks/loot_table/entities/${s.id}.json`,{type:'minecraft:entity',pools:[]});
  lang[`entity.birdsandflocks.${s.id}`]=s.name;
  lang[`item.birdsandflocks.${s.id}_spawn_egg`]=`${s.name} Spawn Egg`;
}
const habitats={
  verdant_parakeet:{weight:10,biomes:['#minecraft:is_jungle','minecraft:bamboo_jungle','minecraft:forest']},
  cloud_dove:{weight:10,biomes:['minecraft:plains','minecraft:sunflower_plains','minecraft:meadow','minecraft:flower_forest','minecraft:cherry_grove']},
  sable_raven:{weight:8,biomes:['#minecraft:is_forest','#minecraft:is_taiga','#minecraft:is_hill']},
  grove_finch:{weight:12,biomes:['#minecraft:is_forest','minecraft:flower_forest','minecraft:meadow']},
  azure_swift:{weight:10,biomes:['minecraft:plains','minecraft:sunflower_plains','minecraft:meadow','#minecraft:is_savanna','#minecraft:is_hill']},
  dusk_owl:{weight:8,biomes:['#minecraft:is_forest','#minecraft:is_taiga','minecraft:grove']},
};
write('data/birdsandflocks/tags/block/bird_spawnable_on.json',{
  replace:false,values:['#minecraft:dirt','#minecraft:leaves','minecraft:moss_block','minecraft:snow_block'],
});
// Integration is activated by mod presence, without linking to Witchcraft classes.
const witchcraft={grove_finch:'gilded_grove',azure_swift:'sorblands',dusk_owl:null};
const loaded={type:'neoforge:mod_loaded',modid:'witchcraft'};
for(const [id,habitat] of Object.entries(habitats)) {
  const integrated=Object.hasOwn(witchcraft,id);
  write(`data/birdsandflocks/tags/worldgen/biome/spawns_${id}.json`,{replace:false,values:habitat.biomes});
  const modifier={type:'neoforge:add_spawns',biomes:`#birdsandflocks:spawns_${id}`,
    spawners:{type:`birdsandflocks:${id}`,weight:habitat.weight,minCount:4,maxCount:6}};
  if(integrated)modifier['neoforge:conditions']=[{type:'neoforge:not',value:loaded}];
  write(`data/birdsandflocks/neoforge/biome_modifier/add_${id}_spawns.json`,modifier);
  if(integrated) {
    const biome=witchcraft[id];
    write(`data/birdsandflocks/tags/worldgen/biome/witchcraft/spawns_${id}.json`,{
      replace:false,values:biome?[{id:`witchcraft:${biome}`,required:false}]:[],
    });
    // Owls remain available through eggs/commands, but receive no integrated natural spawn entry.
    if(biome)write(`data/birdsandflocks/neoforge/biome_modifier/witchcraft_${id}_spawns.json`,{
      ...modifier,biomes:`#birdsandflocks:witchcraft/spawns_${id}`,'neoforge:conditions':[loaded],
    });
  }
}
fs.writeFileSync(langPath,JSON.stringify(lang,null,2)+'\n');
console.log('Wrote six bird skins, flock eggs, habitats, empty death loot tables and names; removed retired feather resources.');
