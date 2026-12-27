package dev.standplay

// Normalized coordinates keep the motion independent of resolution. Only the active
// face's field is compiled, so a frame never evaluates any of the other effects.
internal fun motionShader(face: Face): String {
    val field = when (face) {
        Face.Brush -> """
            float3 c = float3(.984);
            float2 q = p;
            if (res.y > res.x) q = p.yx;
            float x = q.x;
            float y = q.y;
            // Short, irregular bristles follow the moving ends of each stroke.
            float tooth = fract(x * 49. + .31*sin(x*179.)) - .5;
            float sy = y + tooth * .19 + .08 * sin(x*42. + t);
            for (int i=0; i<5; ++i) {
                float a = float(i);
                float2 z = float2((x - .807 + a*.132) / (.171 + .008*sin(a*13.)),
                     (sy - .54 - .45*sin(.77*t + a*1.04 + .42)) / .83);
                z.x += .04 * sin(6.*z.y + 1.6*a);
                float d = length(z);
                float3 dye = float3(1.,.32,.61);
                if (i==1) dye = float3(1.,.26,.08);
                if (i==2) dye = mix(float3(1.,.6,.0),float3(1.,.16,.03),smoothstep(-.9,.74,z.y));
                if (i==3) dye = float3(.015,.243,.49);
                if (i==4) dye = float3(.018,.178,.15);
                float brush = 1. - smoothstep(.98,1.,d);
                float pigment = 1. - smoothstep(.44,1.05,d);
                if (c.r > .97 && c.g > .95) pigment = 1.;
                c = mix(c,dye,brush * (.11+.89*pigment));
            }
            return c;
        """
        Face.Aurora -> """
            float2 q = p;
            if (res.y > res.x) q.x += .1*sin(5.*q.y);
            float x = q.x + .052*sin(t*.57+q.y*2.);
            float y = q.y + .047*sin(t*.69+3.*x);
            float arc = y - (.60+.13*sin(.61*t))*x*x;
            float3 sky = mix(float3(.44,.49,.68),float3(.98,.19,.09),
                 smoothstep(.07,.96,x - .39*y + .12*sin(.39*t)));
            float ribbons = sin(43.*arc + .8*cos(5.*x-t))*.5+.5;
            sky = mix(sky,float3(1.,.665,.53),(.12+.4*ribbons)*smoothstep(-.28,.28,arc));
            float green = y - .76*x*x;
            float fronds = sin(26.*x - 13.*y + 2.6*sin(4.*x+t*.4));
            float3 moss = mix(float3(.18,.24,.045),float3(.33,.52,.57),smoothstep(.08,.69,x));
            moss = mix(moss,float3(.086,.226,.055), smoothstep(.51,1.,y + .15*fronds));
            float threshold = .495 + .31*x*x - smoothstep(.27,.98,x)*(.94+.13*fronds);
            float blur = .031+.21*smoothstep(.01,.75,x);
            return mix(sky, moss, smoothstep(threshold-blur, threshold+blur, green));
        """
        Face.Ribbon -> """
            float2 q = res.x > res.y ? p : p.yx;
            float a = q.x * 8.64 + .32*t - .88;
            float offset = q.y - .5 - .187*sin(a);
            float edge = abs(offset) - .198;
            float phase = q.x + .103*t + .028*offset*cos(a) - .015*sin(2.*a);
            float u = fract(phase + .055);
            float3 blue = float3(.025,.413,.819);
            float3 c = mix(blue, float3(.947,.587,.726), smoothstep(.02,.24,u));
            c = mix(c, float3(.986,.746,.066), smoothstep(.23,.46,u));
            c = mix(c, float3(1.,.229,.004), smoothstep(.42,.56,u));
            c = mix(c, float3(.096,.202,.116), smoothstep(.54,.695,u));
            c = mix(c, float3(.0,.294,.202), smoothstep(.672,.81,u));
            c = mix(c, blue, smoothstep(.76,1.,u));
            c = mix(c, float3(1.), .16*smoothstep(.08,.21,abs(offset)));
            return mix(c, float3(.914,.898,.874),smoothstep(-.009,.004,edge));
        """
        Face.Lava -> """
            float2 q = p * float2(5.8,3.8);
            float s = t*.32;
            q += .91*sin(q.yx*1.48+float2(s,-s));
            q += .55*cos(q.yx*1.8+float2(-s,s*1.4));
            q += .29*sin(q.yx*2.8+float2(s*.6,s*1.3));
            float f = .5 + .23*sin(q.x + s) + .24*cos(q.y-s*.72) + .14*sin(q.x+q.y+s*.6);
            float3 c = mix(float3(1.,.25,.015),float3(1.,.215,.548),smoothstep(.09,.31,f));
            c = mix(c, float3(.54,.16,1.), smoothstep(.29,.49,f));
            c = mix(c, float3(.121,.774,1.),smoothstep(.43,.62,f));
            return mix(c, float3(1.,.265,.0),smoothstep(.79,.91,f));
        """
        Face.Halftone -> """
            float pitch = min(res.x,res.y) / 32.5;
            float2 g = p*res/pitch;
            float2 cell = floor(g);
            float2 q = cell*.081;
            float x = q.x + t*.66;
            float y = q.y - t*.34;
            float f = sin(x + .79*sin(2.*y)) + .74*cos(2.7*y+sin(x*.9)) +
                        .57*sin(2.*x-y*2.5 + sin(y*4.)) + .25*sin(5.*x+6.*y);
            float speck = fract(52.982*fract(dot(cell,float2(.06711,.00584))));
            float cloud = smoothstep(-.39,1.23,f + (speck-.5)*.85);
            float radius = .087 + cloud*.18;
            float aa = min(.16,.93/pitch);
            float dotMask = 1. - smoothstep(radius-aa,radius+aa,length(fract(g)-.5));
            return float3((.16 + .56*cloud) * dotMask);
        """
        Face.Reel -> """
            float2 q = (p-.5) * float2(1.96,1.);
            float3 c = float3(.075,.063,.426);
            float2 v = q - float2(.22*cos(.83*t),.432*cos(.84*t));
            float2 w = q - float2(-.212*sin(.67*t),-.49*sin(.95*t + .72));
            float f = exp(-dot(v,v)*7.) + .73*exp(-dot(w,w)*8.);
            c = mix(c,float3(.225,.22,.75),smoothstep(.04,.72,f));
            return mix(c, float3(.72,.429,.394), smoothstep(.42,1.12,f));
        """
        Face.Dusk -> """
            float2 q = p * float2(1.85,1.);
            float3 c = mix(float3(.58,.24,.63),float3(.106,.25,.415),smoothstep(-.16,.92,q.x));
            float2 v = q - float2(1.29+.38*sin(t*.48),.02+.18*cos(t*.68));
            c = mix(c,float3(.954,.799,.68),exp(-dot(v,v)*2.7));
            v = q - float2(.52+.35*sin(t*.62),.105+.12*sin(.35*t));
            c = mix(c,float3(.1,.27,.46),exp(-dot(v,v)*9.));
            float2 front = q - float2(1.36+.27*sin(1.-t*.68),1.07-.33*sin(.68*t));
            float h = length(front*float2(.86,1.4))+.063*sin(q.x*6.-t*.93);
            float3 shade = mix(float3(.068,.217,.244),float3(.065,.27,.523),
                               smoothstep(-.3,.99,q.x*.64-q.y*.47));
            return mix(c,shade,1.-smoothstep(.72,1.13,h));
        """
        Face.Prism -> """
            float n = res.x > res.y ? 12. : 7.;
            float slice = fract(p.x*n);
            float phase = (floor(p.x*n)+.5)/n*6.283185 + t*.59;
            float v = p.y + .31*(slice-.5) - .151*cos(phase+1.9);
            v += .057*sin(phase + 4.*v);
            float3 c = mix(float3(.734,.742,.962),float3(.23,.424,.842),smoothstep(.025,.32,v));
            c = mix(c, float3(.043,.092,.216),smoothstep(.25,.472,v));
            c = mix(c, float3(.47,.054,.02),smoothstep(.442,.535,v));
            c = mix(c, float3(1.,.322,.012),smoothstep(.51,.697,v));
            c = mix(c, float3(1.,.72,.514),smoothstep(.685,.91,v));
            return mix(c, float3(.86,.786,.973),smoothstep(.884,1.01,v));
        """
        else -> error("No motion background for $face")
    }
    val grain = if (face == Face.Reel) ".082" else ".024"
    return """
        uniform float2 res;
        uniform float time;
        float3 field(float2 p, float t) {
            $field
        }
        half4 main(float2 xy) {
            float noise = fract(52.982 * fract(dot(floor(xy),float2(.06711056,.00583715)))) - .5;
            return half4(clamp(field(xy/res,time)+noise*$grain,0.,1.),1.);
        }
    """
}
