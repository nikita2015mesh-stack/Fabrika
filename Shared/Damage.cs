using Microsoft.Xna.Framework;
public partial class FactoryGame
{
    internal readonly record struct CellVoxel(Vector3 P,float Step,Color Color,bool Burnt=false,bool Hidden=false);
    internal sealed class DamageModel
    {
        readonly Plan plan;
        public readonly Dictionary<int,List<CellVoxel>> Cells=new();
        public readonly Vector3[] Impacts=new Vector3[8];
        public int Count,Tracks,Wheels;
        public bool Engine;
        public float Effect;
        public float Mobility=>Tracks==3?0:(Tracks!=0?.36f:1)*(Engine?.48f:1)*Math.Max(.45f,1-Wheels*.15f);
        public string Status=>Tracks switch{
            3=>"ХОД ПОТЕРЯН",1=>"ЛЕВАЯ ГУСЕНИЦА",2=>"ПРАВАЯ ГУСЕНИЦА",
            _=>Engine?"МОТОР ПОВРЕЖДЕН":Wheels>0?"КАТОК ПОВРЕЖДЕН":Count>0?"ПРОБОИНА":"БЕЗ ПОВРЕЖДЕНИЙ"};
        public DamageModel(Plan d){
            plan=d;
            foreach(var p in d.Parts){
                var list=Cells[p.Id]=new();
                bool hollow=p.Points.Count==0&&p.Slope==0&&p.K is Kind.Днище or Kind.Борт or Kind.Крыша;
                PixelModel.Bake(p,true,false,0,(x,y,z,s,c)=>{
                    bool inside=hollow&&z-p.Z>s&&p.Z+p.H-z>s&&
                        Math.Abs(x-p.X)<p.L/2f-s-3&&Math.Abs(y-p.Y)<p.Width/2-s-3&&p.Angle==0;
                    list.Add(new(new(x,y,z),s,c,Hidden:inside));
                });
            }
        }
        // Find the first surviving chunk along the shot in hull coordinates.
        public void Strike(float direction,float offset){
            if(Count>=Impacts.Length)return;
            var forward=Heading(direction);
            var side=new Vector2(-forward.Y,forward.X);
            float best=float.MaxValue;
            Vector3 center=default;
            foreach(var p in plan.Parts){
                if(p.Gun||p.K==Kind.Башня||p.Z>26)continue;
                foreach(var cell in Cells[p.Id]){
                    var xy=new Vector2(cell.P.X,cell.P.Y);
                    float across=Vector2.Dot(xy,side)-offset;
                    float high=cell.P.Z-13;
                    float score=Vector2.Dot(xy,forward)+.6f*across*across+.24f*high*high;
                    if(score<best){best=score;center=cell.P;}
                }
            }
            if(best<float.MaxValue)Carve(center);
        }
        public void Carve(Vector3 center){
            if(Count>=Impacts.Length)return;
            Impacts[Count++]=center;Effect=.65f;
            foreach(var p in plan.Parts){
                if(p.K==Kind.Башня||p.Gun)continue;
                var cells=Cells[p.Id];
                int before=cells.Count,write=0;
                for(int i=0;i<before;i++){
                    var cell=cells[i];
                    var delta=cell.P-center;
                    float d=delta.LengthSquared();
                    float rough=((int)Math.Abs(cell.P.X*13+cell.P.Y*7+cell.P.Z*5)%5)*13;
                    if(d<212+rough)continue;
                    if(d<495+rough)cell=cell with{Hidden=false}; 
                    if(d<360+rough)cell=cell with{Burnt=true,Color=d<283+rough?(rough<25?new Color(16,19,23):new Color(46,39,36)):(rough>38?new Color(169,115,64):new Color(72,73,65))};
                    cells[write++]=cell;
                }
                if(write==before)continue;
                cells.RemoveRange(write,before-write);
                if(p.K==Kind.Лента&&before-write>=Math.Max(3,before/14))Tracks|=p.Y<0?1:2;
                if(p.Wheel&&write<before*.6f){cells.Clear();Wheels++;}
                if(p.K==Kind.Мотор&&write<before*.85f)Engine=true;
            }
        }
        public void Write(BinaryWriter w){
            w.Write((float)Count);
            foreach(var v in Impacts){w.Write(v.X);w.Write(v.Y);w.Write(v.Z);}
        }
        public void Read(BinaryReader r){
            int count=Math.Clamp((int)r.ReadSingle(),0,Impacts.Length);
            for(int i=0;i<Impacts.Length;i++){
                var v=new Vector3(r.ReadSingle(),r.ReadSingle(),r.ReadSingle());
                if(i>=Count&&i<count)Carve(v);
            }
        }
    }
    bool inspectEnemy;
    float inspectAngle;
    void InspectDamage(){
        int i=inspectEnemy?1-local:local;
        var d=drivers[i];var damage=d.Wreck;
        Box(0,0,1120,740,Ink);
        Text(drivers[local].Life>0?"ПОБЕДА":"ПОРАЖЕНИЕ",560,58,Gold,25);
        Text((inspectEnemy?"ПРОТИВНИК / ":"ВАШ ТАНК / ")+tanks[i].Name,560,119,Color.White,18);
        for(int x=46;x<1100;x+=32)for(int y=160;y<565;y+=32)Box(x,y,3,3,Panel);
        model.Show(this,tanks[i],new(128,115,864,486),inspectAngle,.42f,1.42f,enemy:inspectEnemy,
            main:d.Aim-d.Hull,aux:d.Aux-d.Hull+.0001f,damage:damage);
        Text(damage.Status+"  /  HP "+d.Life+"  /  ПРОБОИН "+damage.Count,560,580,Mint,16);
        Text("ВЕДИ ПАЛЬЦЕМ ДЛЯ ПОВОРОТА",560,621,Color.White,13);
        Box(25,655,340,65,Panel);Text("< АРЕНА",195,688,Color.White,17);
        Box(384,655,710,65,Gold);Text(inspectEnemy?"СВОЯ МАШИНА":"МАШИНА ПРОТИВНИКА",739,688,Ink,17);
    }
}


