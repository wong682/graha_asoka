import {NextRequest,NextResponse} from 'next/server';
import {schedule,BookingError} from '@/lib/server/booking-data';
import {getWibDateString} from '@/lib/domain/rules';
export const dynamic='force-dynamic';
export async function GET(req:NextRequest){try{return NextResponse.json((await schedule(req.nextUrl.searchParams.get('date')||getWibDateString())).publicData,{headers:{'Cache-Control':'no-store'}});}catch(e){return NextResponse.json({error:e instanceof BookingError?e.message:'Gagal memuat jadwal.'},{status:e instanceof BookingError?e.status:500});}}
