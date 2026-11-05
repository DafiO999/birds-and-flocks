// Native-resolution bird skins, feather icons and spawn-egg resources; no external art.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { png } from './native-png.mjs';

const resources=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'../src/main/resources');
const species=[
  {id:'grove_finch',name:'Grove Finch',body:0xE4B449,light:0xF3D782,shade:0xB48335,wing:0x8E713D,tip:0x665033,head:0xEBC15D,tail:0xB88D3D,belly:0xF3E3B6,beak:0xD88654,feet:0xA77A43,plume:{ink:0x7A4B14,shadow:0xC98A22,base:0xEDB93A,light:0xF8D764,hot:0xFFF1AA,shaft:0xFFF3C8},shine:[[8,5],[7,6],[6,7]]},
  {id:'azure_swift',name:'Azure Swift',body:0x2C819F,light:0x65B2C0,shade:0x1E5577,wing:0x215C7C,tip:0x173E59,head:0x3893AE,tail:0x20536E,belly:0xD6E9DE,beak:0x293E4C,feet:0x344A56,plume:{ink:0x143C5C,shadow:0x1F6E92,base:0x2F9DBE,light:0x6CCBD8,hot:0xD4F5EC,shaft:0xD4F5EC},shine:[[8,6],[7,7],[6,8]]},
  {id:'dusk_owl',name:'Dusk Owl',body:0x806D93,light:0xAD98BD,shade:0x594A6A,wing:0x695675,tip:0x4F425E,head:0x8F7AA2,tail:0x705A82,belly:0xE8D9B8,beak:0xBC8B4E,feet:0xA77E4A,plume:{ink:0x43305C,shadow:0x6B5683,base:0x8D77A6,light:0xB7A3CB,hot:0xEBDDBF,shaft:0xE6D8B5},shine:[[8,5],[7,6],[6,7]]},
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
  feathers(24,0,14,9,s.wing,mix(s.wing,s.tip,.7),s.light);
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
  } else {
    // The two side faces of a 3x3x3 head begin at (0,19) and (6,19).
    pixels[20][1]=0x202020;pixels[20][7]=0x202020;
  }
  return png(64,64,(x,y)=>rgba(pixels[y][x]));
}
// Hand-set outer silhouettes (outline included): per row y, the [left,right] columns of the feather.
// The shaft runs along x+y=15 from a short quill at the lower left to a pointed tip at the upper right;
// the dark contour is continuous around vane, tip and quill (docs/birds.md).
// `bites` nick a few edge pixels so the vane reads as separated barbs, like the vanilla feather.
const featherShapes={
  grove_finch:{rows:{1:[14,14],2:[12,14],3:[10,13],4:[8,13],5:[6,12],6:[5,12],7:[4,11],8:[3,11],9:[4,10],10:[4,8],11:[3,5],12:[2,4],13:[1,3],14:[2,2]},bites:[]},
  azure_swift:{rows:{1:[14,14],2:[13,14],3:[11,13],4:[9,12],5:[7,12],6:[6,11],7:[5,10],8:[4,10],9:[4,9],10:[4,8],11:[3,5],12:[2,4],13:[1,3],14:[2,2]},bites:[]},
  dusk_owl:{rows:{1:[12,13],2:[10,14],3:[8,14],4:[7,14],5:[5,14],6:[4,13],7:[4,12],8:[3,11],9:[3,10],10:[3,9],11:[3,5],12:[2,4],13:[1,3],14:[2,2]},bites:[]},
};
function feather(s) {
  const {rows,bites}=featherShapes[s.id],cut=new Set(bites.map(([x,y])=>`${x},${y}`));
  const solid=(x,y)=>{const run=rows[y];return !!run && x>=run[0] && x<=run[1] && !cut.has(`${x},${y}`);};
  // Mod style: deep hue-shifted outline, chunky shadow/base/light ramp, hot highlight cluster; no pure black.
  const {ink,shadow,base,light,hot,shaft}=s.plume,quillEnd=mix(shaft,ink,.3);
  const pixels=Array.from({length:16},()=>Array(16).fill(null)),isInk=Array.from({length:16},()=>Array(16).fill(false));
  for(let y=0;y<16;y++)for(let x=0;x<16;x++) {
    if(!solid(x,y))continue;
    if(!solid(x-1,y)||!solid(x+1,y)||!solid(x,y-1)||!solid(x,y+1)){pixels[y][x]=ink;isInk[y][x]=true;}
  }
  for(let y=0;y<16;y++)for(let x=0;x<16;x++) {
    if(!solid(x,y)||isInk[y][x])continue;
    // Lit vane above the shaft, base vane below it, a one-pixel shadow band along the lower-right ink.
    let color=x+y<15?light:base;
    if(x+y>15 && (isInk[y][x+1]||isInk[y+1][x]))color=shadow;
    if(x+y===15)color=shaft;
    pixels[y][x]=color;
  }
  if(s.id==='dusk_owl') {
    // Two cream bars cross the vane, perpendicular to the shaft, like a barred owl wing feather.
    const bar=mix(hot,light,.35);
    for(let y=0;y<16;y++)for(let x=0;x<16;x++)if(pixels[y][x]!==null && !isInk[y][x] && x+y!==15 && [-3,5].includes(x-y))pixels[y][x]=bar;
  }
  for(const [x,y] of s.shine)if(pixels[y][x]!==null && !isInk[y][x])pixels[y][x]=hot;
  pixels[13][2]=quillEnd;
  return png(16,16,(x,y)=>pixels[y][x]===null?[0,0,0,0]:rgba(pixels[y][x]));
}
function write(file,content) {
  const target=path.join(resources,file);fs.mkdirSync(path.dirname(target),{recursive:true});
  fs.writeFileSync(target,Buffer.isBuffer(content)?content:JSON.stringify(content,null,2)+'\n');
}
const langPath=path.join(resources,'assets/birdsandflocks/lang/en_us.json'),lang=JSON.parse(fs.readFileSync(langPath,'utf8'));
for(const s of species) {
  write(`assets/birdsandflocks/textures/entity/${s.id}.png`,skin(s));
  write(`assets/birdsandflocks/models/item/${s.id}_spawn_egg.json`,{parent:'minecraft:item/template_spawn_egg'});
  write(`assets/birdsandflocks/textures/item/${s.id}_feather.png`,feather(s));
  write(`assets/birdsandflocks/models/item/${s.id}_feather.json`,{parent:'minecraft:item/generated',textures:{layer0:`birdsandflocks:item/${s.id}_feather`}});
  write(`data/birdsandflocks/loot_table/entities/${s.id}.json`,{type:'minecraft:entity',pools:[]});
  lang[`entity.birdsandflocks.${s.id}`]=s.name;
  lang[`item.birdsandflocks.${s.id}_spawn_egg`]=`${s.name} Spawn Egg`;
  lang[`item.birdsandflocks.${s.id}_feather`]=`${s.name} Feather`;
}
const habitats={
  grove_finch:{weight:12,biomes:['#minecraft:is_forest','minecraft:flower_forest','minecraft:meadow',{id:'witchcraft:gilded_grove',required:false}]},
  azure_swift:{weight:10,biomes:['minecraft:plains','minecraft:sunflower_plains','minecraft:meadow','#minecraft:is_savanna','#minecraft:is_hill']},
  dusk_owl:{weight:8,biomes:['#minecraft:is_forest','#minecraft:is_taiga','minecraft:grove',{id:'witchcraft:gilded_grove',required:false}]},
};
for(const [id,habitat] of Object.entries(habitats)) {
  write(`data/birdsandflocks/tags/worldgen/biome/spawns_${id}.json`,{replace:false,values:habitat.biomes});
  write(`data/birdsandflocks/neoforge/biome_modifier/add_${id}_spawns.json`,{
    type:'neoforge:add_spawns',biomes:`#birdsandflocks:spawns_${id}`,
    spawners:{type:`birdsandflocks:${id}`,weight:habitat.weight,minCount:4,maxCount:6},
  });
}
fs.writeFileSync(langPath,JSON.stringify(lang,null,2)+'\n');
console.log('Wrote three bird skins, feather icons/items, spawn eggs, empty death loot tables and names.');
