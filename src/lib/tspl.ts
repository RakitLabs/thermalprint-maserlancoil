export type PrintConfig={width:number;height:number;gap:number;threshold:number;copies:number};
export function makeTspl(canvas:HTMLCanvasElement,cfg:PrintConfig):Uint8Array{
 const w=Math.round(cfg.width*8),h=Math.round(cfg.height*8);
 const tmp=document.createElement('canvas');tmp.width=w;tmp.height=h;
 const t=tmp.getContext('2d',{willReadFrequently:true})!;
 t.fillStyle='#FFFFFF';t.fillRect(0,0,w,h);t.drawImage(canvas,0,0,w,h);
 const data=t.getImageData(0,0,w,h).data;const row=Math.ceil(w/8);const bytes=new Uint8Array(row*h);
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){const i=(y*w+x)*4;const lum=0.299*data[i]+0.587*data[i+1]+0.114*data[i+2];if(lum<cfg.threshold)bytes[y*row+(x>>3)]|=0x80>>(x&7);}
 const direction=cfg.width>=cfg.height?1:0;const header=`SIZE ${cfg.width} mm,${cfg.height} mm\r\nGAP ${cfg.gap} mm,0 mm\r\nDIRECTION ${direction}\r\nCLS\r\nBITMAP 0,0,${row},${h},0,`;
 const head=new TextEncoder().encode(header),tail=new TextEncoder().encode('\r\nPRINT 1,'+cfg.copies+'\r\n');
 const out=new Uint8Array(head.length+bytes.length+tail.length);out.set(head);out.set(bytes,head.length);out.set(tail,head.length+bytes.length);return out;
}