import { useEffect, useRef } from 'react';
import * as THREE from 'three';
import { EffectComposer } from 'three/examples/jsm/postprocessing/EffectComposer.js';
import { OutputPass } from 'three/examples/jsm/postprocessing/OutputPass.js';
import { RenderPass } from 'three/examples/jsm/postprocessing/RenderPass.js';
import { UnrealBloomPass } from 'three/examples/jsm/postprocessing/UnrealBloomPass.js';
import { RoomEnvironment } from 'three/examples/jsm/environments/RoomEnvironment.js';

interface HeroScene3DProps {
  isPlaying: boolean;
  prefersReduced: boolean;
  onWebGLUnavailable?: () => void;
}

const SVG_SCALE = 0.036;
const toWorld = (x: number, y: number): [number, number] => [
  (x - 50) * SVG_SCALE,
  (50 - y) * SVG_SCALE,
];

function buildTopLobeShape(): THREE.Shape {
  const s = new THREE.Shape();
  s.moveTo(...toWorld(10, 16.5));
  s.bezierCurveTo(...toWorld(10, 7.2), ...toWorld(20.1, 1.6), ...toWorld(28.1, 6.3));
  s.lineTo(...toWorld(85.5, 39.7));
  s.bezierCurveTo(...toWorld(87.8, 41.0), ...toWorld(89.4, 42.8), ...toWorld(90.2, 44.8));
  s.bezierCurveTo(...toWorld(75.2, 52.8), ...toWorld(64.5, 60.5), ...toWorld(52.8, 56.5));
  s.bezierCurveTo(...toWorld(40.5, 52.2), ...toWorld(31.5, 36.8), ...toWorld(10, 44.5));
  s.closePath();
  return s;
}

function buildBottomLobeShape(): THREE.Shape {
  const s = new THREE.Shape();
  s.moveTo(...toWorld(10, 54.8));
  s.bezierCurveTo(...toWorld(30.8, 46.8), ...toWorld(40.2, 61.6), ...toWorld(53.0, 66.2));
  s.bezierCurveTo(...toWorld(66.2, 70.9), ...toWorld(77.2, 62.4), ...toWorld(90.8, 53.8));
  s.bezierCurveTo(...toWorld(90.4, 56.8), ...toWorld(88.6, 59.6), ...toWorld(85.5, 61.4));
  s.lineTo(...toWorld(28.1, 94.7));
  s.bezierCurveTo(...toWorld(20.1, 99.4), ...toWorld(10, 93.8), ...toWorld(10, 84.5));
  s.closePath();
  return s;
}

function createFresnelMaterial(
  colorA: string,
  colorB: string,
  colorC: string,
  intensity: number
): THREE.ShaderMaterial {
  return new THREE.ShaderMaterial({
    transparent: true,
    depthWrite: false,
    blending: THREE.AdditiveBlending,
    uniforms: {
      uColorA: { value: new THREE.Color(colorA) },
      uColorB: { value: new THREE.Color(colorB) },
      uColorC: { value: new THREE.Color(colorC) },
      uTime: { value: 0 },
      uIntensity: { value: intensity },
      uPulse: { value: 0 },
    },
    vertexShader: /* glsl */ `
      varying vec3 vNormalView;
      varying vec3 vViewPos;
      varying vec3 vLocalPos;
      void main() {
        vLocalPos = position;
        vec4 mvPos = modelViewMatrix * vec4(position, 1.0);
        vViewPos = -mvPos.xyz;
        vNormalView = normalize(normalMatrix * normal);
        gl_Position = projectionMatrix * mvPos;
      }
    `,
    fragmentShader: /* glsl */ `
      uniform vec3 uColorA;
      uniform vec3 uColorB;
      uniform vec3 uColorC;
      uniform float uTime;
      uniform float uIntensity;
      uniform float uPulse;
      varying vec3 vNormalView;
      varying vec3 vViewPos;
      varying vec3 vLocalPos;
      void main() {
        vec3 n = normalize(vNormalView);
        vec3 v = normalize(vViewPos);
        float ndv = abs(dot(n, v));
        float fresnel = pow(1.0 - clamp(ndv, 0.0, 1.0), 2.35);
        float core = pow(1.0 - clamp(ndv, 0.0, 1.0), 6.0);
        float t = clamp((vLocalPos.x + 1.6) / 3.2, 0.0, 1.0);
        float shimmer = 0.5 + 0.5 * sin(uTime * 0.9 + vLocalPos.y * 2.2 - vLocalPos.x * 1.4);
        vec3 grad = mix(uColorA, uColorB, smoothstep(0.05, 0.65, t));
        grad = mix(grad, uColorC, smoothstep(0.58, 1.0, t) * (0.65 + 0.35 * shimmer));
        float alpha = (fresnel * 0.92 + core * 0.65) * (uIntensity + uPulse * 0.85);
        gl_FragColor = vec4(grad * (1.2 + uPulse * 1.1), alpha);
      }
    `,
  });
}

function createBackdropMaterial(): THREE.ShaderMaterial {
  const srgbBase = new THREE.Color('#09080e').convertSRGBToLinear();
  const srgbIndigo = new THREE.Color('#3b1b7a').convertSRGBToLinear();
  const srgbViolet = new THREE.Color('#7c3aed').convertSRGBToLinear();
  const srgbEmerald = new THREE.Color('#1ed760').convertSRGBToLinear();
  return new THREE.ShaderMaterial({
    depthWrite: false,
    depthTest: false,
    uniforms: {
      uTime: { value: 0 },
      uPointer: { value: new THREE.Vector2(0, 0) },
      uPulse: { value: 0 },
      uPulseOrigin: { value: new THREE.Vector2(0.7, 0.5) },
      uAspect: { value: 1.6 },
      uBase: { value: srgbBase },
      uIndigo: { value: srgbIndigo },
      uViolet: { value: srgbViolet },
      uEmerald: { value: srgbEmerald },
    },
    vertexShader: /* glsl */ `
      varying vec2 vUv;
      void main() {
        vUv = uv;
        gl_Position = vec4(position.xy, 0.999, 1.0);
      }
    `,
    fragmentShader: /* glsl */ `
      uniform float uTime;
      uniform vec2 uPointer;
      uniform float uPulse;
      uniform vec2 uPulseOrigin;
      uniform float uAspect;
      uniform vec3 uBase;
      uniform vec3 uIndigo;
      uniform vec3 uViolet;
      uniform vec3 uEmerald;
      varying vec2 vUv;

      void main() {
        vec2 uv = vUv;
        vec2 asp = vec2(uAspect, 1.0);

        vec2 p1 = vec2(
          0.26 + sin(uTime * 0.22) * 0.05 + uPointer.x * 0.03,
          0.62 + cos(uTime * 0.18) * 0.04 + uPointer.y * 0.025
        );
        float d1 = length((uv - p1) * asp);
        float glow1 = exp(-d1 * d1 * 2.5);

        vec2 p2 = vec2(
          0.74 + cos(uTime * 0.19) * 0.05 + uPointer.x * 0.04,
          0.48 + sin(uTime * 0.24) * 0.04 + uPointer.y * 0.03
        );
        float d2 = length((uv - p2) * asp);
        float glow2 = exp(-d2 * d2 * 3.2);

        vec2 p3 = vec2(
          0.66 + sin(uTime * 0.14 + 1.4) * 0.04,
          0.64 + cos(uTime * 0.16) * 0.04
        );
        float d3 = length((uv - p3) * asp);
        float glow3 = exp(-d3 * d3 * 4.4);

        vec3 col = uBase;
        col += uIndigo * glow1 * 0.44;
        col += uViolet * glow3 * 0.16;
        col += uEmerald * glow2 * 0.11;

        // Subtle click shockwave illumination
        float dp = length((uv - uPulseOrigin) * asp);
        float wave = exp(-pow((dp - (1.0 - uPulse) * 0.85) * 9.0, 2.0)) * uPulse;
        col += mix(uViolet, uEmerald, uv.x) * wave * 0.18;

        // Seamless bottom fade into exact #09080e so hero meets next section invisibly
        float bottomFade = smoothstep(0.0, 0.28, uv.y);
        col = mix(uBase, col, bottomFade);

        gl_FragColor = vec4(col, 1.0);
      }
    `,
  });
}

interface RibbonState {
  mesh: THREE.Mesh;
  geometry: THREE.BufferGeometry;
  material: THREE.ShaderMaterial;
  positions: Float32Array;
  dispY: Float32Array;
  dispZ: Float32Array;
  velY: Float32Array;
  velZ: Float32Array;
  segments: number;
  width: number;
  yBase: number;
  zBase: number;
  amp: number;
  freq: number;
  speed: number;
  phase: number;
  halfThickness: number;
}

function createRibbon(config: {
  segments: number;
  span: number;
  yBase: number;
  zBase: number;
  amp: number;
  freq: number;
  speed: number;
  phase: number;
  halfThickness: number;
  colorA: string;
  colorB: string;
  opacity: number;
}): RibbonState {
  const { segments, span } = config;
  const vertCount = (segments + 1) * 2;
  const positions = new Float32Array(vertCount * 3);
  const uvs = new Float32Array(vertCount * 2);
  const indices: number[] = [];

  for (let i = 0; i <= segments; i++) {
    const u = i / segments;
    uvs[i * 4 + 0] = u;
    uvs[i * 4 + 1] = 0;
    uvs[i * 4 + 2] = u;
    uvs[i * 4 + 3] = 1;
    if (i < segments) {
      const a = i * 2;
      const b = a + 1;
      const c = a + 2;
      const d = a + 3;
      indices.push(a, c, b, b, c, d);
    }
  }

  const geometry = new THREE.BufferGeometry();
  geometry.setAttribute('position', new THREE.BufferAttribute(positions, 3));
  geometry.setAttribute('uv', new THREE.BufferAttribute(uvs, 2));
  geometry.setIndex(indices);

  const material = new THREE.ShaderMaterial({
    transparent: true,
    depthWrite: false,
    side: THREE.DoubleSide,
    blending: THREE.AdditiveBlending,
    uniforms: {
      uColorA: { value: new THREE.Color(config.colorA) },
      uColorB: { value: new THREE.Color(config.colorB) },
      uOpacity: { value: config.opacity },
      uTime: { value: 0 },
      uPulse: { value: 0 },
    },
    vertexShader: /* glsl */ `
      varying vec2 vUv;
      void main() {
        vUv = uv;
        gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
      }
    `,
    fragmentShader: /* glsl */ `
      uniform vec3 uColorA;
      uniform vec3 uColorB;
      uniform float uOpacity;
      uniform float uTime;
      uniform float uPulse;
      varying vec2 vUv;
      void main() {
        float across = 1.0 - abs(vUv.y * 2.0 - 1.0);
        float core = pow(clamp(across, 0.0, 1.0), 2.4);
        float edgeFade = smoothstep(0.0, 0.14, vUv.x) * smoothstep(1.0, 0.86, vUv.x);
        float flow = 0.5 + 0.5 * sin(vUv.x * 10.0 - uTime * 1.4);
        vec3 col = mix(uColorA, uColorB, clamp(vUv.x + 0.18 * sin(uTime * 0.5), 0.0, 1.0));
        float boost = 0.85 + 0.35 * flow + uPulse * 0.7;
        gl_FragColor = vec4(col * boost, core * edgeFade * (uOpacity + uPulse * 0.18));
      }
    `,
  });

  const mesh = new THREE.Mesh(geometry, material);
  mesh.frustumCulled = false;

  return {
    mesh,
    geometry,
    material,
    positions,
    dispY: new Float32Array(segments + 1),
    dispZ: new Float32Array(segments + 1),
    velY: new Float32Array(segments + 1),
    velZ: new Float32Array(segments + 1),
    segments,
    width: span,
    yBase: config.yBase,
    zBase: config.zBase,
    amp: config.amp,
    freq: config.freq,
    speed: config.speed,
    phase: config.phase,
    halfThickness: config.halfThickness,
  };
}

function createSoftParticleMaterial(sizeScale: number, gpuDrift = false): THREE.ShaderMaterial {
  return new THREE.ShaderMaterial({
    transparent: true,
    depthWrite: false,
    blending: THREE.AdditiveBlending,
    uniforms: {
      uSizeScale: { value: sizeScale },
      uTime: { value: 0 },
    },
    vertexShader: gpuDrift
      ? /* glsl */ `
          attribute float aSize;
          attribute float aAlpha;
          attribute vec3 aColor;
          attribute float aSpeed;
          attribute float aPhase;
          uniform float uSizeScale;
          uniform float uTime;
          varying float vAlpha;
          varying vec3 vColor;
          void main() {
            vAlpha = aAlpha * (0.78 + 0.22 * sin(uTime * aSpeed * 1.4 + aPhase));
            vColor = aColor;
            vec3 p = position;
            p.y += sin(uTime * aSpeed + aPhase) * 0.32;
            p.x += cos(uTime * aSpeed * 0.72 + aPhase * 1.3) * 0.18;
            vec4 mvPos = modelViewMatrix * vec4(p, 1.0);
            gl_PointSize = clamp(aSize * uSizeScale * (18.0 / max(1.0, -mvPos.z)), 1.5, 42.0);
            gl_Position = projectionMatrix * mvPos;
          }
        `
      : /* glsl */ `
          attribute float aSize;
          attribute float aAlpha;
          attribute vec3 aColor;
          uniform float uSizeScale;
          varying float vAlpha;
          varying vec3 vColor;
          void main() {
            vAlpha = aAlpha;
            vColor = aColor;
            vec4 mvPos = modelViewMatrix * vec4(position, 1.0);
            gl_PointSize = clamp(aSize * uSizeScale * (18.0 / max(1.0, -mvPos.z)), 1.5, 42.0);
            gl_Position = projectionMatrix * mvPos;
          }
        `,
    fragmentShader: /* glsl */ `
      varying float vAlpha;
      varying vec3 vColor;
      void main() {
        float d = length(gl_PointCoord - vec2(0.5));
        if (d > 0.5) discard;
        float glow = pow(1.0 - d * 2.0, 2.2);
        gl_FragColor = vec4(vColor * (1.1 + glow * 0.55), glow * vAlpha);
      }
    `,
  });
}

function shortestAngleDiff(current: number, target: number): number {
  const twoPi = Math.PI * 2;
  let diff = ((target - current + Math.PI) % twoPi) - Math.PI;
  if (diff < -Math.PI) diff += twoPi;
  return diff;
}

export default function HeroScene3D({
  isPlaying,
  prefersReduced,
  onWebGLUnavailable,
}: HeroScene3DProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const isPlayingRef = useRef(isPlaying);
  const prefersReducedRef = useRef(prefersReduced);

  useEffect(() => {
    isPlayingRef.current = isPlaying;
  }, [isPlaying]);

  useEffect(() => {
    prefersReducedRef.current = prefersReduced;
  }, [prefersReduced]);

  useEffect(() => {
    const container = containerRef.current;
    if (!container) return;

    const isMobile =
      window.matchMedia('(max-width: 767px)').matches ||
      window.matchMedia('(pointer: coarse)').matches;

    let renderer: THREE.WebGLRenderer;
    try {
      renderer = new THREE.WebGLRenderer({
        antialias: !isMobile,
        alpha: false,
        powerPreference: isMobile ? 'default' : 'high-performance',
      });
    } catch {
      onWebGLUnavailable?.();
      return;
    }

    const dpr = Math.min(window.devicePixelRatio || 1, isMobile ? 1.25 : 1.5);
    renderer.setPixelRatio(dpr);
    renderer.transmissionResolutionScale = 0.5;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.0;
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.domElement.style.display = 'block';
    renderer.domElement.style.width = '100%';
    renderer.domElement.style.height = '100%';
    renderer.domElement.style.touchAction = 'pan-y';
    container.appendChild(renderer.domElement);

    const scene = new THREE.Scene();
    const camera = new THREE.PerspectiveCamera(36, 1, 0.1, 60);
    camera.position.set(0, 0, 8.6);

    // Subtle studio environment reflections for frosted liquid-glass extrusion
    const pmremGenerator = new THREE.PMREMGenerator(renderer);
    const roomEnv = new RoomEnvironment();
    const envTarget = pmremGenerator.fromScene(roomEnv, 0.04);
    scene.environment = envTarget.texture;
    roomEnv.dispose();
    pmremGenerator.dispose();

    // Backdrop aurora shader quad
    const backdropGeo = new THREE.PlaneGeometry(2, 2);
    const backdropMat = createBackdropMaterial();
    const backdropMesh = new THREE.Mesh(backdropGeo, backdropMat);
    backdropMesh.frustumCulled = false;
    backdropMesh.renderOrder = -10;
    scene.add(backdropMesh);

    // Studio lighting tuned to deep obsidian violet (#a855f7) + velvety emerald (#1ed760)
    const ambientLight = new THREE.AmbientLight('#a78bfa', 0.3);
    scene.add(ambientLight);

    const keyLight = new THREE.DirectionalLight('#ede9fe', 1.35);
    keyLight.position.set(4.5, 5.2, 6.0);
    scene.add(keyLight);

    const violetRim = new THREE.PointLight('#a855f7', 10.5, 18, 1.8);
    violetRim.position.set(-1.5, 2.8, 3.6);
    scene.add(violetRim);

    const greenRim = new THREE.PointLight('#1ed760', 8.5, 18, 1.85);
    greenRim.position.set(5.4, -2.0, 2.8);
    scene.add(greenRim);

    const backLight = new THREE.PointLight('#7c3aed', 7.5, 16, 1.9);
    backLight.position.set(2.2, 0.4, -3.4);
    scene.add(backLight);

    // Bendable 3D sound ribbons
    const ribbonConfigs = [
      { segments: isMobile ? 48 : 84, span: 15.5, yBase: -0.78, zBase: -1.1, amp: 0.34, freq: 0.56, speed: 0.65, phase: 0.0, halfThickness: 0.055, colorA: '#a855f7', colorB: '#1ed760', opacity: 0.52 },
      { segments: isMobile ? 48 : 84, span: 15.5, yBase: -0.18, zBase: -1.55, amp: 0.42, freq: 0.42, speed: 0.48, phase: 1.8, halfThickness: 0.075, colorA: '#7c3aed', colorB: '#c084fc', opacity: 0.40 },
      { segments: isMobile ? 48 : 84, span: 15.5, yBase: -1.35, zBase: -0.7, amp: 0.28, freq: 0.68, speed: 0.82, phase: 3.1, halfThickness: 0.042, colorA: '#1ed760', colorB: '#6ee7b7', opacity: 0.46 },
      { segments: isMobile ? 48 : 84, span: 15.5, yBase: 0.62, zBase: -2.0, amp: 0.36, freq: 0.38, speed: 0.36, phase: 4.4, halfThickness: 0.085, colorA: '#c084fc', colorB: '#1ed760', opacity: 0.28 },
      { segments: isMobile ? 48 : 84, span: 15.5, yBase: -1.85, zBase: -1.8, amp: 0.30, freq: 0.52, speed: 0.58, phase: 2.3, halfThickness: 0.048, colorA: '#5b2be0', colorB: '#1ed760', opacity: 0.34 },
    ];
    const ribbons = ribbonConfigs.map(createRibbon);
    const ribbonGroup = new THREE.Group();
    ribbons.forEach((r) => ribbonGroup.add(r.mesh));
    scene.add(ribbonGroup);

    // Extruded Cadence Play-Wave logo centerpiece
    const logoAnchor = new THREE.Group();
    const logoSpin = new THREE.Group();
    logoAnchor.add(logoSpin);
    scene.add(logoAnchor);

    const extrudeSettings: THREE.ExtrudeGeometryOptions = {
      depth: 0.44,
      bevelEnabled: true,
      bevelThickness: 0.11,
      bevelSize: 0.085,
      bevelSegments: isMobile ? 4 : 7,
      curveSegments: isMobile ? 20 : 36,
    };

    const topGeo = new THREE.ExtrudeGeometry(buildTopLobeShape(), extrudeSettings);
    topGeo.translate(0, 0, -0.22);
    topGeo.computeVertexNormals();

    const bottomGeo = new THREE.ExtrudeGeometry(buildBottomLobeShape(), extrudeSettings);
    bottomGeo.translate(0, 0, -0.22);
    bottomGeo.computeVertexNormals();

    const topMat = isMobile
      ? new THREE.MeshPhysicalMaterial({
          color: new THREE.Color('#271645'),
          emissive: new THREE.Color('#5b21b6'),
          emissiveIntensity: 0.24,
          roughness: 0.22,
          metalness: 0.36,
          clearcoat: 1.0,
          clearcoatRoughness: 0.1,
          transparent: true,
          opacity: 0.84,
        })
      : new THREE.MeshPhysicalMaterial({
          color: new THREE.Color('#1f1238'),
          emissive: new THREE.Color('#4c1d95'),
          emissiveIntensity: 0.16,
          transmission: 0.84,
          thickness: 1.5,
          ior: 1.48,
          roughness: 0.18,
          metalness: 0.08,
          clearcoat: 1.0,
          clearcoatRoughness: 0.08,
          attenuationColor: new THREE.Color('#a855f7'),
          attenuationDistance: 1.7,
          envMapIntensity: 1.35,
        });

    const bottomMat = isMobile
      ? new THREE.MeshPhysicalMaterial({
          color: new THREE.Color('#102624'),
          emissive: new THREE.Color('#0e6b3d'),
          emissiveIntensity: 0.22,
          roughness: 0.20,
          metalness: 0.38,
          clearcoat: 1.0,
          clearcoatRoughness: 0.1,
          transparent: true,
          opacity: 0.84,
        })
      : new THREE.MeshPhysicalMaterial({
          color: new THREE.Color('#0e1f22'),
          emissive: new THREE.Color('#0b5d35'),
          emissiveIntensity: 0.14,
          transmission: 0.82,
          thickness: 1.4,
          ior: 1.5,
          roughness: 0.16,
          metalness: 0.08,
          clearcoat: 1.0,
          clearcoatRoughness: 0.08,
          attenuationColor: new THREE.Color('#1ed760'),
          attenuationDistance: 1.85,
          envMapIntensity: 1.35,
        });

    const topMesh = new THREE.Mesh(topGeo, topMat);
    const bottomMesh = new THREE.Mesh(bottomGeo, bottomMat);
    logoSpin.add(topMesh, bottomMesh);

    // Custom Fresnel rim shells for vivid violet/emerald edge luminescence
    const topRimMat = createFresnelMaterial('#c084fc', '#a855f7', '#1ed760', 0.82);
    const bottomRimMat = createFresnelMaterial('#1ed760', '#a855f7', '#c4b5fd', 0.72);
    const topRimMesh = new THREE.Mesh(topGeo, topRimMat);
    topRimMesh.scale.setScalar(1.014);
    const bottomRimMesh = new THREE.Mesh(bottomGeo, bottomRimMat);
    bottomRimMesh.scale.setScalar(1.014);
    logoSpin.add(topRimMesh, bottomRimMesh);

    // Crisp beveled edge lines for precision hardware feel
    const topEdgesGeo = new THREE.EdgesGeometry(topGeo, 26);
    const bottomEdgesGeo = new THREE.EdgesGeometry(bottomGeo, 26);
    const topEdgesMat = new THREE.LineBasicMaterial({
      color: '#d8b4fe',
      transparent: true,
      opacity: 0.42,
      blending: THREE.AdditiveBlending,
      depthWrite: false,
    });
    const bottomEdgesMat = new THREE.LineBasicMaterial({
      color: '#6ee7b7',
      transparent: true,
      opacity: 0.36,
      blending: THREE.AdditiveBlending,
      depthWrite: false,
    });
    logoSpin.add(
      new THREE.LineSegments(topEdgesGeo, topEdgesMat),
      new THREE.LineSegments(bottomEdgesGeo, bottomEdgesMat)
    );

    // Ambient floating dust particles
    const ambientCount = isMobile ? 75 : 220;
    const ambPositions = new Float32Array(ambientCount * 3);
    const ambColors = new Float32Array(ambientCount * 3);
    const ambSizes = new Float32Array(ambientCount);
    const ambAlphas = new Float32Array(ambientCount);
    const ambSpeeds = new Float32Array(ambientCount);
    const ambPhases = new Float32Array(ambientCount);
    const palette = [
      new THREE.Color('#c084fc'),
      new THREE.Color('#a855f7'),
      new THREE.Color('#1ed760'),
      new THREE.Color('#e9d5ff'),
    ];

    for (let i = 0; i < ambientCount; i++) {
      ambPositions[i * 3 + 0] = (Math.random() - 0.5) * 14.5;
      ambPositions[i * 3 + 1] = (Math.random() - 0.5) * 6.8;
      ambPositions[i * 3 + 2] = -3.8 + Math.random() * 5.6;
      const c = palette[Math.floor(Math.random() * palette.length)];
      ambColors[i * 3 + 0] = c.r;
      ambColors[i * 3 + 1] = c.g;
      ambColors[i * 3 + 2] = c.b;
      ambSizes[i] = 0.8 + Math.random() * 2.1;
      ambAlphas[i] = 0.16 + Math.random() * 0.48;
      ambSpeeds[i] = 0.18 + Math.random() * 0.42;
      ambPhases[i] = Math.random() * Math.PI * 2;
    }

    const ambGeo = new THREE.BufferGeometry();
    ambGeo.setAttribute('position', new THREE.BufferAttribute(ambPositions, 3));
    ambGeo.setAttribute('aColor', new THREE.BufferAttribute(ambColors, 3));
    ambGeo.setAttribute('aSize', new THREE.BufferAttribute(ambSizes, 1));
    ambGeo.setAttribute('aAlpha', new THREE.BufferAttribute(ambAlphas, 1));
    ambGeo.setAttribute('aSpeed', new THREE.BufferAttribute(ambSpeeds, 1));
    ambGeo.setAttribute('aPhase', new THREE.BufferAttribute(ambPhases, 1));
    const ambMat = createSoftParticleMaterial(dpr * (isMobile ? 2.1 : 2.6), true);
    const ambPoints = new THREE.Points(ambGeo, ambMat);
    scene.add(ambPoints);

    // Click burst particle pool (zero per-click allocations)
    const burstCount = isMobile ? 96 : 240;
    const burstPos = new Float32Array(burstCount * 3);
    const burstVel = new Float32Array(burstCount * 3);
    const burstCol = new Float32Array(burstCount * 3);
    const burstSize = new Float32Array(burstCount);
    const burstAlpha = new Float32Array(burstCount);
    const burstLife = new Float32Array(burstCount);
    const burstMaxLife = new Float32Array(burstCount);
    let burstCursor = 0;

    for (let i = 0; i < burstCount; i++) {
      burstPos[i * 3 + 2] = -999;
      burstAlpha[i] = 0;
    }

    const burstGeo = new THREE.BufferGeometry();
    const burstPosAttr = new THREE.BufferAttribute(burstPos, 3);
    const burstColAttr = new THREE.BufferAttribute(burstCol, 3);
    const burstSizeAttr = new THREE.BufferAttribute(burstSize, 1);
    const burstAlphaAttr = new THREE.BufferAttribute(burstAlpha, 1);
    burstGeo.setAttribute('position', burstPosAttr);
    burstGeo.setAttribute('aColor', burstColAttr);
    burstGeo.setAttribute('aSize', burstSizeAttr);
    burstGeo.setAttribute('aAlpha', burstAlphaAttr);
    const burstMat = createSoftParticleMaterial(dpr * (isMobile ? 3.2 : 4.2));
    const burstPoints = new THREE.Points(burstGeo, burstMat);
    burstPoints.frustumCulled = false;
    scene.add(burstPoints);

    // Shockwave ring on click
    const ringGeo = new THREE.RingGeometry(0.86, 1.0, 64);
    const ringMat = new THREE.ShaderMaterial({
      transparent: true,
      depthWrite: false,
      side: THREE.DoubleSide,
      blending: THREE.AdditiveBlending,
      uniforms: {
        uColorA: { value: new THREE.Color('#c084fc') },
        uColorB: { value: new THREE.Color('#1ed760') },
        uOpacity: { value: 0 },
      },
      vertexShader: /* glsl */ `
        varying vec2 vUv;
        void main() {
          vUv = uv;
          gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
        }
      `,
      fragmentShader: /* glsl */ `
        uniform vec3 uColorA;
        uniform vec3 uColorB;
        uniform float uOpacity;
        varying vec2 vUv;
        void main() {
          vec3 col = mix(uColorA, uColorB, vUv.x);
          gl_FragColor = vec4(col * 1.4, uOpacity);
        }
      `,
    });
    const shockRing = new THREE.Mesh(ringGeo, ringMat);
    shockRing.visible = false;
    scene.add(shockRing);

    // Selective Bloom composer at half resolution on desktop (4x lighter, identical soft glow)
    let composer: EffectComposer | null = null;
    let bloomPass: UnrealBloomPass | null = null;
    if (!isMobile) {
      composer = new EffectComposer(renderer);
      composer.setPixelRatio(dpr);
      composer.addPass(new RenderPass(scene, camera));
      bloomPass = new UnrealBloomPass(new THREE.Vector2(1, 1), 0.30, 0.48, 0.86);
      composer.addPass(bloomPass);
      composer.addPass(new OutputPass());
    }

    // Interaction state
    const DEFAULT_ROT_X = 0.14;
    const DEFAULT_ROT_Y = -0.34;
    let rotX = DEFAULT_ROT_X;
    let rotY = DEFAULT_ROT_Y;
    let velRotX = 0;
    let velRotY = 0;
    let isPointerDown = false;
    let isDragging = false;
    let downX = 0;
    let downY = 0;
    let lastDragX = 0;
    let lastDragY = 0;
    let lastInteractAt = -10;
    let hoverNdcX = 0;
    let hoverNdcY = 0;
    let smoothHoverX = 0;
    let smoothHoverY = 0;
    let cursorWorldX = 99;
    let cursorWorldY = 99;
    let lastCursorWorldX = 99;
    let lastCursorWorldY = 99;
    let pulse = 0;
    let shockAge = 99;
    let shockOrigin = new THREE.Vector3();
    let elapsedTime = 0;
    let rafId = 0;
    let lastFrameTime = performance.now();

    let cachedW = 1;
    let cachedH = 1;
    let cachedRect: DOMRect | null = null;
    let inViewport = true;
    let tabVisible = !document.hidden;
    let currentDpr = dpr;
    let frameSamples = 0;
    let frameTimeSum = 0;
    let qualityDropped = false;

    const raycaster = new THREE.Raycaster();
    const ndcVec = new THREE.Vector2();
    const zPlane = new THREE.Plane(new THREE.Vector3(0, 0, 1), 0);
    const hitPoint = new THREE.Vector3();

    const updateLayout = () => {
      cachedW = Math.max(1, container.clientWidth);
      cachedH = Math.max(1, container.clientHeight);
      camera.aspect = cachedW / cachedH;
      camera.updateProjectionMatrix();
      renderer.setSize(cachedW, cachedH, false);
      backdropMat.uniforms.uAspect.value = cachedW / cachedH;
      if (composer && bloomPass) {
        composer.setSize(cachedW, cachedH);
        bloomPass.setSize(Math.max(1, Math.floor(cachedW * 0.5)), Math.max(1, Math.floor(cachedH * 0.5)));
      }
      cachedRect = renderer.domElement.getBoundingClientRect();
      if (cachedW >= 1024) {
        logoAnchor.position.set(2.15, 0.08, 0.15);
        logoAnchor.scale.setScalar(1.02);
      } else if (cachedW >= 640) {
        logoAnchor.position.set(1.45, 0.12, -0.35);
        logoAnchor.scale.setScalar(0.8);
      } else {
        logoAnchor.position.set(0.32, 0.3, -0.9);
        logoAnchor.scale.setScalar(0.6);
      }
    };

    const projectPointerToWorld = (clientX: number, clientY: number) => {
      const rect = cachedRect ?? renderer.domElement.getBoundingClientRect();
      ndcVec.x = ((clientX - rect.left) / Math.max(1, rect.width)) * 2 - 1;
      ndcVec.y = -((clientY - rect.top) / Math.max(1, rect.height)) * 2 + 1;
      raycaster.setFromCamera(ndcVec, camera);
      raycaster.ray.intersectPlane(zPlane, hitPoint);
      return {
        uvX: (clientX - rect.left) / Math.max(1, rect.width),
        uvY: 1 - (clientY - rect.top) / Math.max(1, rect.height),
        x: hitPoint.x,
        y: hitPoint.y,
      };
    };

    const emitBurst = (worldX: number, worldY: number, uvX: number, uvY: number) => {
      pulse = 1;
      shockAge = 0;
      shockOrigin.set(worldX, worldY, 0.25);
      shockRing.position.copy(shockOrigin);
      shockRing.visible = true;
      backdropMat.uniforms.uPulseOrigin.value.set(uvX, uvY);

      const emitCount = isMobile ? 28 : 48;
      for (let k = 0; k < emitCount; k++) {
        const i = burstCursor;
        burstCursor = (burstCursor + 1) % burstCount;

        const theta = Math.random() * Math.PI * 2;
        const phi = (Math.random() - 0.5) * Math.PI * 0.9;
        const speed = 1.6 + Math.random() * 4.4;
        burstPos[i * 3 + 0] = worldX + (Math.random() - 0.5) * 0.2;
        burstPos[i * 3 + 1] = worldY + (Math.random() - 0.5) * 0.2;
        burstPos[i * 3 + 2] = 0.2 + (Math.random() - 0.5) * 0.4;
        burstVel[i * 3 + 0] = Math.cos(theta) * Math.cos(phi) * speed;
        burstVel[i * 3 + 1] = Math.sin(theta) * Math.cos(phi) * speed;
        burstVel[i * 3 + 2] = Math.sin(phi) * speed * 0.7;

        const c = k % 2 === 0 ? palette[0] : palette[2];
        burstCol[i * 3 + 0] = c.r;
        burstCol[i * 3 + 1] = c.g;
        burstCol[i * 3 + 2] = c.b;
        burstSize[i] = 1.2 + Math.random() * 2.4;
        burstMaxLife[i] = 0.75 + Math.random() * 0.75;
        burstLife[i] = burstMaxLife[i];
        burstAlpha[i] = 0.95;
      }

      // Plucked ripple impulse through every ribbon
      for (const r of ribbons) {
        for (let i = 0; i <= r.segments; i++) {
          const rx = (i / r.segments - 0.5) * r.width;
          const dx = rx - worldX;
          const dy = r.yBase - worldY;
          const dist = Math.hypot(dx, dy);
          const falloff = Math.exp(-dist * dist * 0.22);
          r.velY[i] += (dy >= 0 ? 1 : -1) * falloff * 3.8;
          r.velZ[i] += falloff * 2.4;
        }
      }

      burstPosAttr.needsUpdate = true;
      burstColAttr.needsUpdate = true;
      burstSizeAttr.needsUpdate = true;
      burstAlphaAttr.needsUpdate = true;
    };

    const renderFrame = (dt: number, animate: boolean) => {
      if (animate) {
        elapsedTime += dt;
        pulse = Math.max(0, pulse - dt * 1.65);
        shockAge += dt;
      }

      const scrollFactor = Math.min(1, Math.max(0, window.scrollY / Math.max(1, window.innerHeight)));
      smoothHoverX += (hoverNdcX - smoothHoverX) * Math.min(1, dt * 5.2);
      smoothHoverY += (hoverNdcY - smoothHoverY) * Math.min(1, dt * 5.2);

      // Drag inertia + gentle return to hero angle after idle
      if (!isDragging && animate) {
        rotY += velRotY * dt;
        rotX += velRotX * dt;
        const damping = Math.exp(-dt * 4.4);
        velRotY *= damping;
        velRotX *= damping;

        const idleSec = elapsedTime - lastInteractAt;
        if (idleSec > 2.8) {
          const blend = Math.min(1, dt * 1.5);
          rotY += shortestAngleDiff(rotY, DEFAULT_ROT_Y) * blend;
          rotX += (DEFAULT_ROT_X - rotX) * blend;
        }
      }

      const floatY = animate && !prefersReducedRef.current ? Math.sin(elapsedTime * 1.05) * 0.14 : 0;
      const pulseScale = 1 + Math.sin(pulse * Math.PI) * 0.075;
      const baseScale = cachedW >= 1024 ? 1.02 : cachedW >= 640 ? 0.8 : 0.6;
      logoAnchor.scale.setScalar(baseScale * pulseScale * (1 + scrollFactor * 0.12));
      logoAnchor.position.y =
        (cachedW >= 1024 ? 0.08 : cachedW >= 640 ? 0.12 : 0.3) +
        floatY -
        scrollFactor * 0.45;

      // Subtle continuous breath + hover tilt layered on top of user drag rotation
      const breathY = animate && !prefersReducedRef.current ? Math.sin(elapsedTime * 0.55) * 0.08 : 0;
      const breathX = animate && !prefersReducedRef.current ? Math.cos(elapsedTime * 0.42) * 0.04 : 0;
      logoSpin.rotation.y = rotY + breathY + smoothHoverX * 0.22 + scrollFactor * 0.38;
      logoSpin.rotation.x = rotX + breathX - smoothHoverY * 0.16;
      logoSpin.rotation.z = animate && !prefersReducedRef.current ? Math.sin(elapsedTime * 0.48) * 0.025 : 0;

      // Update logo shader uniforms
      topRimMat.uniforms.uTime.value = elapsedTime;
      topRimMat.uniforms.uPulse.value = pulse;
      bottomRimMat.uniforms.uTime.value = elapsedTime;
      bottomRimMat.uniforms.uPulse.value = pulse;

      // Update orbiting rim lights
      violetRim.position.x = -1.4 + Math.sin(elapsedTime * 0.6) * 1.1;
      violetRim.position.y = 2.6 + Math.cos(elapsedTime * 0.5) * 0.7;
      greenRim.position.x = 5.2 + Math.cos(elapsedTime * 0.52) * 1.0;
      greenRim.position.y = -1.8 + Math.sin(elapsedTime * 0.58) * 0.8;

      // Update backdrop uniforms
      backdropMat.uniforms.uTime.value = elapsedTime;
      backdropMat.uniforms.uPointer.value.set(smoothHoverX, smoothHoverY);
      backdropMat.uniforms.uPulse.value = pulse;

      // Update bendable 3D sound ribbons (guitar-string spring physics)
      const cursorMoveY = Math.max(-0.8, Math.min(0.8, cursorWorldY - lastCursorWorldY));
      const cursorSpeed = Math.hypot(cursorWorldX - lastCursorWorldX, cursorMoveY);
      const springK = 24.0;
      const damp = Math.exp(-dt * 5.8);

      for (const r of ribbons) {
        r.material.uniforms.uTime.value = elapsedTime;
        r.material.uniforms.uPulse.value = pulse;

        for (let i = 0; i <= r.segments; i++) {
          const u = i / r.segments;
          const x = (u - 0.5) * r.width;
          const waveY =
            r.yBase +
            Math.sin(x * r.freq + elapsedTime * r.speed + r.phase) * r.amp +
            Math.cos(x * r.freq * 0.52 - elapsedTime * r.speed * 0.7 + r.phase) * (r.amp * 0.45);

          if (animate && !isDragging) {
            const dx = x - cursorWorldX;
            const dy = waveY - cursorWorldY;
            const distSq = dx * dx + dy * dy;
            if (distSq < 3.6 && cursorSpeed > 0.002) {
              const force = Math.exp(-distSq * 0.85) * cursorMoveY * 22.0;
              r.velY[i] += force;
              r.velZ[i] += Math.exp(-distSq * 0.85) * Math.min(1.5, cursorSpeed * 4.2);
            }
          }

          if (animate) {
            r.velY[i] += -r.dispY[i] * springK * dt;
            r.velZ[i] += -r.dispZ[i] * springK * dt;
            r.velY[i] *= damp;
            r.velZ[i] *= damp;
            r.dispY[i] = Math.max(-1.6, Math.min(1.6, r.dispY[i] + r.velY[i] * dt));
            r.dispZ[i] = Math.max(-1.2, Math.min(1.2, r.dispZ[i] + r.velZ[i] * dt));
          }

          const y = waveY + r.dispY[i];
          const z =
            r.zBase +
            Math.sin(x * 0.35 + elapsedTime * 0.42 + r.phase) * 0.35 +
            r.dispZ[i];

          const vIdx = i * 6;
          r.positions[vIdx + 0] = x;
          r.positions[vIdx + 1] = y - r.halfThickness;
          r.positions[vIdx + 2] = z;
          r.positions[vIdx + 3] = x;
          r.positions[vIdx + 4] = y + r.halfThickness;
          r.positions[vIdx + 5] = z;
        }
        (r.geometry.attributes.position as THREE.BufferAttribute).needsUpdate = true;
      }

      lastCursorWorldX = cursorWorldX;
      lastCursorWorldY = cursorWorldY;

      // Update ambient particles on GPU (zero CPU loop / zero buffer upload)
      ambMat.uniforms.uTime.value = elapsedTime;
      ambPoints.position.x = -smoothHoverX * 0.38;
      ambPoints.position.y = -smoothHoverY * 0.24 - scrollFactor * 0.35;

      // Update burst particles
      if (animate) {
        let dirty = false;
        const drag = Math.exp(-dt * 2.4);
        for (let i = 0; i < burstCount; i++) {
          if (burstLife[i] <= 0) continue;
          dirty = true;
          burstLife[i] -= dt;
          if (burstLife[i] <= 0) {
            burstLife[i] = 0;
            burstAlpha[i] = 0;
            burstPos[i * 3 + 2] = -999;
            continue;
          }
          burstVel[i * 3 + 0] *= drag;
          burstVel[i * 3 + 1] *= drag;
          burstVel[i * 3 + 2] *= drag;
          burstPos[i * 3 + 0] += burstVel[i * 3 + 0] * dt;
          burstPos[i * 3 + 1] += burstVel[i * 3 + 1] * dt;
          burstPos[i * 3 + 2] += burstVel[i * 3 + 2] * dt;
          const lifeRatio = burstLife[i] / Math.max(0.01, burstMaxLife[i]);
          burstAlpha[i] = lifeRatio * lifeRatio;
        }
        if (dirty) {
          burstPosAttr.needsUpdate = true;
          burstAlphaAttr.needsUpdate = true;
        }
      }

      // Update shockwave ring
      if (shockRing.visible) {
        const progress = shockAge / 0.85;
        if (progress >= 1) {
          shockRing.visible = false;
          ringMat.uniforms.uOpacity.value = 0;
        } else {
          const eased = 1 - Math.pow(1 - progress, 3);
          shockRing.scale.setScalar(0.25 + eased * 4.2);
          ringMat.uniforms.uOpacity.value = (1 - progress) * 0.58;
        }
      }

      if (composer) {
        composer.render();
      } else {
        renderer.render(scene, camera);
      }
    };

    const scheduleSingleRender = () => {
      if (!isPlayingRef.current || prefersReducedRef.current) {
        renderFrame(0.016, false);
      }
    };

    const onPointerDown = (e: PointerEvent) => {
      if (e.button !== 0 && e.pointerType === 'mouse') return;
      isPointerDown = true;
      isDragging = false;
      downX = e.clientX;
      downY = e.clientY;
      lastDragX = e.clientX;
      lastDragY = e.clientY;
      velRotX = 0;
      velRotY = 0;
      lastInteractAt = elapsedTime;
    };

    const onPointerMove = (e: PointerEvent) => {
      const rect = cachedRect ?? renderer.domElement.getBoundingClientRect();
      hoverNdcX = ((e.clientX - rect.left) / Math.max(1, rect.width)) * 2 - 1;
      hoverNdcY = -((e.clientY - rect.top) / Math.max(1, rect.height)) * 2 + 1;

      const world = projectPointerToWorld(e.clientX, e.clientY);
      cursorWorldX = world.x;
      cursorWorldY = world.y;

      if (!isPointerDown) return;

      const moved = Math.hypot(e.clientX - downX, e.clientY - downY);
      if (!isDragging && moved > 5) {
        isDragging = true;
      }
      if (isDragging) {
        const dx = e.clientX - lastDragX;
        const dy = e.clientY - lastDragY;
        lastDragX = e.clientX;
        lastDragY = e.clientY;
        const sens = 0.0085;
        rotY += dx * sens;
        rotX += dy * sens;
        velRotY = (dx * sens) / 0.016;
        velRotX = (dy * sens) / 0.016;
        lastInteractAt = elapsedTime;
        scheduleSingleRender();
      }
    };

    const onPointerUp = (e: PointerEvent) => {
      if (!isPointerDown) return;
      const wasClick = !isDragging && Math.hypot(e.clientX - downX, e.clientY - downY) <= 5;
      isPointerDown = false;
      isDragging = false;
      lastInteractAt = elapsedTime;

      if (wasClick) {
        const world = projectPointerToWorld(e.clientX, e.clientY);
        emitBurst(world.x, world.y, world.uvX, world.uvY);
        if (!isPlayingRef.current) renderFrame(0.016, true);
      }
    };

    const onPointerLeave = () => {
      isPointerDown = false;
      isDragging = false;
      hoverNdcX = 0;
      hoverNdcY = 0;
      cursorWorldX = 99;
      cursorWorldY = 99;
    };

    const canvasEl = renderer.domElement;
    const onScrollCache = () => {
      cachedRect = canvasEl.getBoundingClientRect();
    };
    const onVisibilityChange = () => {
      tabVisible = !document.hidden;
      lastFrameTime = performance.now();
    };
    const io = new IntersectionObserver(
      (entries) => {
        inViewport = entries[0]?.isIntersecting ?? true;
        if (inViewport) lastFrameTime = performance.now();
      },
      { threshold: 0.01 }
    );
    io.observe(container);

    canvasEl.addEventListener('pointerdown', onPointerDown);
    window.addEventListener('pointermove', onPointerMove, { passive: true });
    window.addEventListener('pointerup', onPointerUp);
    window.addEventListener('scroll', onScrollCache, { passive: true });
    document.addEventListener('visibilitychange', onVisibilityChange);
    canvasEl.addEventListener('pointerleave', onPointerLeave);

    updateLayout();
    // Pre-compile shaders once on mount so first click burst never stutters
    renderer.compile(scene, camera);
    renderFrame(0.016, false);

    const ro = new ResizeObserver(() => {
      updateLayout();
      scheduleSingleRender();
    });
    ro.observe(container);

    const tick = (now: number) => {
      rafId = requestAnimationFrame(tick);
      if (!inViewport || !tabVisible || !isPlayingRef.current || prefersReducedRef.current) {
        lastFrameTime = now;
        return;
      }
      const rawMs = now - lastFrameTime;
      const dt = Math.min(0.05, Math.max(0.001, rawMs / 1000));
      lastFrameTime = now;

      // Rolling adaptive quality guard: step down DPR cleanly on weak GPUs
      if (!qualityDropped && rawMs < 120) {
        frameSamples++;
        frameTimeSum += rawMs;
        if (frameSamples >= 30) {
          const avg = frameTimeSum / frameSamples;
          if (avg > 28 && currentDpr > 1.0) {
            currentDpr = 1.0;
            renderer.setPixelRatio(1.0);
            composer?.setPixelRatio(1.0);
            updateLayout();
            qualityDropped = true;
          }
          frameSamples = 0;
          frameTimeSum = 0;
        }
      }

      renderFrame(dt, true);
    };
    rafId = requestAnimationFrame(tick);

    return () => {
      cancelAnimationFrame(rafId);
      ro.disconnect();
      io.disconnect();
      canvasEl.removeEventListener('pointerdown', onPointerDown);
      window.removeEventListener('pointermove', onPointerMove);
      window.removeEventListener('pointerup', onPointerUp);
      window.removeEventListener('scroll', onScrollCache);
      document.removeEventListener('visibilitychange', onVisibilityChange);
      canvasEl.removeEventListener('pointerleave', onPointerLeave);

      topGeo.dispose();
      bottomGeo.dispose();
      topMat.dispose();
      bottomMat.dispose();
      topRimMat.dispose();
      bottomRimMat.dispose();
      topEdgesGeo.dispose();
      bottomEdgesGeo.dispose();
      topEdgesMat.dispose();
      bottomEdgesMat.dispose();
      backdropGeo.dispose();
      backdropMat.dispose();
      ambGeo.dispose();
      ambMat.dispose();
      burstGeo.dispose();
      burstMat.dispose();
      ringGeo.dispose();
      ringMat.dispose();
      ribbons.forEach((r) => {
        r.geometry.dispose();
        r.material.dispose();
      });
      envTarget.dispose();
      composer?.dispose();
      renderer.dispose();
      if (canvasEl.parentElement === container) {
        container.removeChild(canvasEl);
      }
    };
  }, [onWebGLUnavailable]);

  return (
    <div
      ref={containerRef}
      aria-hidden="true"
      className="h-full w-full cursor-grab select-none active:cursor-grabbing"
    />
  );
}
