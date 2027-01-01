using Microsoft.Xna.Framework;
public partial class FactoryGame
{
    readonly List<Vector2> stroke=new();
    Kind sketchKind;
    bool tracing,redraw;
    int rowSide;
    string sketchHint="";
    static bool HandDrawn(Kind k)=>k is Kind.Днище or Kind.Башня or Kind.Рубка or Kind.Лента or Kind.Модуль or Kind.Пулемет or Kind.Ракетница;
    void BeginSketch(Kind k,bool edit=false,int row=0){
        palette=false;stencil=-1;sketchKind=k;redraw=edit;rowSide=row;stroke.Clear();tracing=false;screen=17;sketchHint="";
    }
    bool Polyline=>stencil>=0&&templates[stencil].name=="ЛИНИЯ";
    Vector2 cursor;
    static bool PlaceVertex(List<Vector2> path,Vector2 point,out string hint){
        hint="";
        if(path.Count>0&&Vector2.Distance(path[0],point)<=32){
            if(path.Count>=3)return true;
            hint="НУЖНО МИНИМУМ ТРИ ТОЧКИ";return false;
        }
        if(path.Count==0||Vector2.Distance(path[^1],point)>12)path.Add(point);
        return false;
    }
    void Trace(Vector2 p){
        if(!tracing)return;
        p=Vector2.Clamp(p,new(44,150),new(1076,574));
        if(Polyline){cursor=p;return;}
        if(stencil>=0){if(stroke.Count==0)anchor=p;Stamp(p);return;}
        if(stroke.Count==0||Vector2.Distance(stroke[^1],p)>=6){
            if(stroke.Count<700)stroke.Add(p);
        }
    }
    static List<Vector2> SimplifyLoop(List<Vector2> path){
        var v=new List<Vector2>(path);
        while(v.Count>3){
            float best=float.MaxValue;int removeAt=0;
            for(int i=0;i<v.Count;i++){
                var a=v[(i+v.Count-1)%v.Count];var b=v[(i+1)%v.Count]-a;
                float t=Math.Clamp(Vector2.Dot(v[i]-a,b)/Math.Max(1,b.LengthSquared()),0,1);
                float dist=Vector2.DistanceSquared(v[i],a+b*t);
                if(dist<best){best=dist;removeAt=i;}
            }
            if(best>25&&v.Count<=48)break;
            v.RemoveAt(removeAt);
        }
        return v;
    }
    void FinishSketch(Vector2 pos){
        Trace(pos);tracing=false;
        if(Polyline){
            if(stroke.Count==0&&Vector2.Distance(anchor,cursor)>32)stroke.Add(anchor);
            if(!PlaceVertex(stroke,cursor,out sketchHint))return;
            CommitContour(new(stroke));return;
        }
        if(stroke.Count<4||Vector2.Distance(stroke[0],stroke[^1])>42){sketchHint="ВЕРНИСЬ В ЗЕЛЕНЫЙ КВАДРАТ";return;}
        stroke.RemoveAt(stroke.Count-1);
        CommitContour(stencil<0?SimplifyLoop(stroke):new List<Vector2>(stroke));
    }
    void CommitContour(List<Vector2> v){
        var min=v.Aggregate(Vector2.Min);var max=v.Aggregate(Vector2.Max);
        var span=max-min;
        float area=0;
        for(int i=0;i<v.Count;i++)area+=Shape.Cross(v[i],v[(i+1)%v.Count]);
        if(span.X<65||span.Y<36||Math.Abs(area)<2500){sketchHint="НАРИСУЙ ФИГУРУ КРУПНЕЕ";return;}
        if(Shape.Bad(v.ToArray()).Item1>=0){sketchHint="ЛИНИЯ ПЕРЕСЕКАЕТ СЕБЯ";return;}
        void Fit(Part p){
            bool belt=p.K==Kind.Лента;
            if(!belt&&(!redraw||p.K is Kind.Днище or Kind.Башня or Kind.Рубка or Kind.Модуль or Kind.Пулемет or Kind.Ракетница)){
                float scale=Math.Min((p.K==Kind.Днище?104:p.K is Kind.Башня or Kind.Рубка?36:24)/span.X,(p.K==Kind.Днище?54:p.K is Kind.Башня or Kind.Рубка?32:14)/span.Y);
                p.L=Math.Max(2,(int)MathF.Round(span.X*scale));
                p.W=Math.Max(2,(int)MathF.Round(span.Y*scale));
            }
            var size=new Vector2(p.L,belt?p.H:p.Width);
            var shape=v.Select(a=>(a-(min+max)*.5f)*size/span).ToList();
            if(belt)p.Profile=shape;else p.Points=shape;
        }
        if(redraw)Change((d,p)=>Fit(p));
        else if(rowSide!=0)Change((d,p)=>{
            d.Row(rowSide,count);var belt=d.Parts.Last();Fit(belt);SelectPart(belt.Id);
        });
        else AddPart(sketchKind,Fit);
        solid=true;screen=3;points=false;view=0;pan=Vector2.Zero;zoom=3.1f;
    }
    void Sketch(){
        Text(sketchKind.ToString().ToUpperInvariant()+(sketchKind==Kind.Лента?" / СБОКУ":" / СВЕРХУ"),560,90,Gold,20);
        if(palette){DrawTemplates();return;}
        clip=new(28,130,1064,464);Box(28,130,1064,464,Panel);
        for(int x=40;x<1090;x+=20)for(int y=140;y<590;y+=20)Box(x,y,2,2,new Color(81,107,117));
        for(int i=1;i<stroke.Count;i++)Line(stroke[i-1],stroke[i],Gold,5);
        if(Polyline){
            if(tracing){
                var end=stroke.Count>=3&&Vector2.Distance(cursor,stroke[0])<=32?stroke[0]:cursor;
                Line(stroke.Count==0?anchor:stroke[^1],end,Mint,4);
                Dot((int)end.X-6,(int)end.Y-6,14,14,Mint);
            }
            for(int i=1;i<stroke.Count;i++){
                int px=(int)stroke[i].X,py=(int)stroke[i].Y;
                Dot(px-10,py-10,21,21,Ink);
                Dot(px-7,py-7,15,15,i==stroke.Count-1?Gold:Color.White);
            }
        }
        if((Polyline||stencil<0)&&stroke.Count>0){
            int x=(int)stroke[0].X,y=(int)stroke[0].Y;
            Dot(x-21,y-21,42,42,Mint);Dot(x-14,y-14,28,28,Ink);
        }
        Text(sketchHint!=""?sketchHint:Polyline?(stroke.Count<3?"СТАВЬ ТОЧКИ КАСАНИЕМ":"ПРОДОЛЖАЙ ИЛИ НАЖМИ НА ЗЕЛЕНУЮ ТОЧКУ"):stencil>=0?templates[stencil].name+" / КОСНИСЬ ИЛИ РАСТЯНИ": "ПРОВЕДИ ЗАМКНУТУЮ ЛИНИЮ ОДНИМ ПАЛЬЦЕМ",560,628,sketchHint!=""?Color.Salmon:Mint,16);
        if(Polyline)Btn(225,665,205,"ШАГ НАЗАД",()=>{
            if(stroke.Count>0)stroke.RemoveAt(stroke.Count-1);
            sketchHint="";
        });
        Btn(30,665,Polyline?190:400,"ОТМЕНА",()=>{screen=3;tracing=false;});
        Btn(435,665,250,"ФИГУРЫ",()=>palette=true,true);
        Btn(691,665,400,"ОЧИСТИТЬ",()=>{stroke.Clear();sketchHint="";});
    }
}



