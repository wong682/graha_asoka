import {NextResponse} from 'next/server';
export async function POST(){return NextResponse.json({error:'Fitur sementara dinonaktifkan selama integrasi Supabase.'},{status:503});}
